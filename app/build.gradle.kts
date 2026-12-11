import io.gitlab.arturbosch.detekt.Detekt
import org.cyclonedx.gradle.CycloneDxTask

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
    alias(libs.plugins.cyclonedx)
}

// Version dérivée du tag Git en CI (VERSION_NAME=v1.2.3 → versionName 1.2.3, versionCode 10203)
val versionTag: String = System.getenv("VERSION_NAME")?.removePrefix("v") ?: "0.1.0"
val versionParts = versionTag.split('.', '-').mapNotNull { it.toIntOrNull() } + listOf(0, 0, 0)
val computedVersionCode = versionParts[0] * 10_000 + versionParts[1] * 100 + versionParts[2]

android {
    namespace = "dev.couvrefeu"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.couvrefeu"
        minSdk = 26
        targetSdk = 36
        versionCode = computedVersionCode.coerceAtLeast(1)
        versionName = versionTag
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Alimenté uniquement par des variables d'environnement (secrets GitHub) : rien dans le dépôt
        val storeFilePath = System.getenv("SIGNING_STORE_FILE")
        if (storeFilePath != null) {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        sarifReport = true
        abortOnError = true
        checkDependencies = true
        // Un PendingIntent mutable ou un composant exporté non protégé = erreur bloquante (M06)
        error += listOf("UnspecifiedImmutableFlag", "ExportedReceiver", "ExportedService", "ExportedContentProvider")
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "ObsoleteLintCustomCheck")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Lockfile Gradle pour la SCA (OSV-Scanner lit app/gradle.lockfile)
dependencyLocking {
    lockAllConfigurations()
    lockMode.set(LockMode.LENIENT)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    source.setFrom("src/main/java", "src/test/java")
    parallel = true
}

tasks.withType<Detekt>().configureEach {
    jvmTarget = "17"
    reports {
        sarif.required.set(true)
        html.required.set(true)
        xml.required.set(false)
        txt.required.set(false)
        md.required.set(false)
    }
}

// detekt 1.23 embarque son propre compilateur Kotlin 2.0.21 : on l'isole de la version du projet
configurations.matching { it.name == "detekt" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") useVersion("2.0.21")
    }
}

ktlint {
    android.set(true)
    filter {
        exclude { it.file.path.contains("build") }
    }
}

// NF-Q02 : couverture ≥ 70 % sur la logique métier (couche domaine)
kover {
    reports {
        filters {
            includes { classes("dev.couvrefeu.domain.*") }
        }
        verify {
            rule("Couverture logique métier") {
                minBound(70)
            }
        }
    }
}

// SBOM CycloneDX : uniquement ce qui est embarqué dans l'APK release (NF-S07)
tasks.named<CycloneDxTask>("cyclonedxBom") {
    includeConfigs.set(listOf("releaseRuntimeClasspath"))
    skipConfigs.set(listOf(".*[Tt]est.*", ".*[Dd]ebug.*", "detekt.*", "ktlint.*", "kover.*", "lint.*", "ksp.*"))
    projectType.set(org.cyclonedx.model.Component.Type.APPLICATION)
    includeLicenseText.set(false)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
