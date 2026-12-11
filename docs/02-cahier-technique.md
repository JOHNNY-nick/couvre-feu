# Cahier technique — Couvre-Feu

> Architecture, choix techniques, sécurité applicative et chaîne DevSecOps
> Version 1.1 — décembre 2026 — mise à jour après réalisation (voir §11)

---

## 1. Stack technique

| Domaine | Choix | Justification |
|---------|-------|---------------|
| Langage | Kotlin (dernière version stable) | Langage officiel Android, null safety |
| UI | **Jetpack Compose** + Material 3 | Le modèle « Empty Activity » d'Android Studio génère désormais du Compose. Si tu préfères suivre la roadmap en XML, choisis « Empty Views Activity » : le reste de l'architecture ne change pas. |
| Architecture | MVVM + couche domaine, un seul module `app` (v1) | Simple, testable |
| Injection de dépendances | Injection manuelle (`AppContainer`) | Un seul module : Hilt n'apporterait que du temps de build ; migration possible plus tard |
| Persistance | **Room** (plages, journal) + **DataStore Preferences** (réglages) | DataStore remplace SharedPreferences. `EncryptedSharedPreferences` est **dépréciée** (androidx.security-crypto 1.1.0) : ne pas l'utiliser. |
| Planification | `AlarmManager.setAlarmClock()` + `BroadcastReceiver` | Le plus fiable en Doze ; affiche l'icône réveil, ce qui est honnête pour l'utilisateur |
| Blocage | `DevicePolicyManager` (Device Admin / Device Owner), Lock Task Mode | Aucun root requis |
| Root (option) | `ProcessBuilder("su", "-c", "reboot -p")` | Une seule commande fixe : aucune dépendance ajoutée. `libsu` reste l'option si le mode root s'enrichit |
| Build | Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`) | Versions centralisées, faciles à suivre par Dependabot |
| Qualité | ktlint, detekt, Android Lint, Kover (couverture) | |
| Tests | JUnit 4, kotlinx-coroutines-test, Robolectric | |

`minSdk = 26`, `targetSdk = compileSdk = 36`.

Versions figées dans `gradle/libs.versions.toml` : AGP 8.13.1, Gradle 8.14.3 (somme SHA-256 épinglée dans `gradle-wrapper.properties`), Kotlin 2.2.21, KSP 2.2.21-2.0.4, Compose BOM 2025.11.00, Room 2.8.3, DataStore 1.1.7, detekt 1.23.8, ktlint-gradle 13.1.0, Kover 0.9.3, CycloneDX 2.4.1.

---

## 2. Architecture

```mermaid
flowchart TB
  subgraph UI["Couche présentation (Compose)"]
    Home[Accueil / liste des plages]
    Edit[Édition d'une plage]
    Block[Écran de blocage]
    Settings[Réglages & mode]
    Journal[Journal]
  end
  subgraph Domain["Couche domaine (Kotlin pur, 100 % testable)"]
    Sched[ScheduleCalculator\nprochaine occurrence, chevauchements]
    State[BlockStateMachine]
    Pin[EmergencyPinVerifier]
  end
  subgraph Data["Couche données"]
    Room[(Room : schedules, events)]
    DS[(DataStore : réglages, hash PIN)]
  end
  subgraph System["Intégration système"]
    Alarm[AlarmScheduler\nAlarmManager]
    Rx[BlockReceiver\nBootReceiver\nTimeChangeReceiver]
    Admin[AdminReceiver\nDeviceAdminReceiver]
    Enf[Enforcer\nStandard / Forcé / Extinction]
  end
  UI --> Domain --> Data
  Domain --> Alarm
  Rx --> State --> Enf
  Enf --> Admin
```

### 2.1 Arborescence du code

```
app/src/main/java/dev/couvrefeu/
├── CouvreFeuApp.kt, AppContainer.kt        injection manuelle
├── domain/        Kotlin pur, aucune dépendance Android
│   ├── model/     Schedule, Deadline (double horloge), ActiveBlock, EventType…
│   ├── ScheduleCalculator.kt   occurrences, chevauchements, mode strict
│   ├── BlockStateMachine.kt    états + effets
│   ├── EmergencyPinVerifier.kt PBKDF2 + LockoutPolicy
│   └── JournalStats.kt
├── data/          db/ (Room), prefs/SettingsStore (DataStore device-protected), repository/
├── system/
│   ├── BlockCoordinator.kt     exécute les effets de la machine à états
│   ├── AndroidClock.kt, DeviceState.kt
│   ├── alarm/     AlarmScheduler.kt
│   ├── receiver/  BlockReceiver, BootReceiver, TimeChangeReceiver, ScreenOnReceiver
│   ├── admin/     AdminReceiver.kt
│   ├── enforce/   Enforcer, StandardEnforcer, LockTaskEnforcer, RootEnforcer, DevicePolicies, BlockService
│   └── notify/    Notifier.kt
└── ui/            home/, edit/, block/, settings/, journal/, onboarding/, common/, theme/
```

---

## 3. Modèle de données

```kotlin
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,                // « Sommeil », « Révisions »…
    val startMinuteOfDay: Int,        // 0..1439 (ex. 23:30 → 1410)
    val durationMinutes: Int,         // 15..720 (plafond F-22)
    val daysMask: Int,                // bit 0 = lundi … bit 6 = dimanche ; 0 = une seule fois
    val enabled: Boolean,
    val strict: Boolean,
    val skipUntilWall: Long,          // report de la prochaine occurrence (F-31)
)

@Entity(tableName = "events", indices = [Index("wallClock")])
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EventType,              // BLOCK_STARTED, BLOCK_ENDED, EMERGENCY_EXIT, BYPASS_ATTEMPT, REBOOT_RESUME, OCCURRENCE_SKIPPED
    val wallClock: Long,
    val detail: String? = null,       // codes techniques uniquement (« time_changed »)
    val durationMinutes: Int? = null, // durée effective, pour les statistiques (F-41)
)
```

Le journal est purgé au-delà de 90 jours. Schéma Room exporté dans `app/schemas/`.

DataStore (réglages, **stockage device-protected**, voir ADR 0004) : `enforcementMode`, `warningMinutes`, `pinHash`, `pinSalt`, `pinIterations`, `pinFailedAttempts`, `pinLockout*`, `activeBlock*` (plage, début, `startElapsed`, `endElapsed`, `endWall`, `bootCount`, mode).

---

## 4. Machine à états du blocage

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Armed: plage activée / alarme posée
  Armed --> Warning: T-5 min (notification)
  Warning --> Armed: annulation (si non strict)
  Warning --> Blocking: T0 (BlockReceiver)
  Armed --> Blocking: T0
  Blocking --> Blocking: écran rallumé → reverrouillage (mode Standard)
  Blocking --> Blocking: redémarrage → BootReceiver → reprise
  Blocking --> Released: fin de durée
  Blocking --> Released: code de secours valide (journalisé)
  Released --> Armed: plage récurrente
  Released --> Idle: plage unique
```

### 4.1 Calcul de la fin de blocage : résistance au changement d'heure
Au début du blocage, on enregistre **deux** références :

```kotlin
val endElapsed = SystemClock.elapsedRealtime() + durationMs   // insensible à l'heure système
val endWall    = System.currentTimeMillis()  + durationMs     // utile après un redémarrage
```

- Tant que le téléphone n'a pas redémarré (même `Settings.Global.BOOT_COUNT` et `elapsedRealtime` ≥ départ), on se fie à `elapsedRealtime` : changer l'heure système ne change rien.
- Le temps restant est toujours borné à la durée initiale : reculer l'horloge ne peut pas prolonger un blocage au-delà de 12 h (M11).
- Au redémarrage, l'échéance est « rebasée » sur la nouvelle horloge monotone (`Deadline.startingAt(now, remaining)`).
- Après un redémarrage (`elapsedRealtime` est remis à zéro), on reprend `endWall`. En mode Forcé, l'heure automatique est imposée par la politique Device Owner (`setAutoTimeEnabled`, API 30+), ce qui ferme ce contournement.
- Un `TimeChangeReceiver` (`ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`) journalise un `BYPASS_ATTEMPT` et recalcule les alarmes.

---

## 5. Planification (AlarmManager)

```kotlin
class AlarmScheduler(private val context: Context) {
    private val am = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    fun scheduleStart(scheduleId: Long, triggerAtWall: Long) {
        val operation = PendingIntent.getBroadcast(
            context, scheduleId.toInt(),
            Intent(context, BlockReceiver::class.java)          // intent EXPLICITE
                .setAction(BlockReceiver.ACTION_START)
                .putExtra(BlockReceiver.EXTRA_ID, scheduleId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtWall, show), operation)
    }
}
```

- Si `canScheduleExact()` vaut `false`, l'UI affiche une carte « Autoriser les alarmes exactes » qui ouvre `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`.
- On écoute `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` pour reprogrammer.
- `USE_EXACT_ALARM` est réservée aux apps réveil/agenda selon la politique Play. Comme on distribue hors Play, on reste sur `SCHEDULE_EXACT_ALARM` pour rester correct.
- Reprogrammation après `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET` et `TIMEZONE_CHANGED`.

---

## 6. Les trois modes de blocage

### 6.1 Mode Standard — Device Admin
- `AdminReceiver : DeviceAdminReceiver`, politique `force-lock` uniquement (moindre privilège).
- À T0 : `dpm.lockNow()` puis lancement de `BlockActivity` (plein écran, `showWhenLocked`).
- Pendant la plage, un receiver dynamique enregistré par un **service de premier plan** (`foregroundServiceType="specialUse"`, avec notification permanente) écoute `ACTION_USER_PRESENT` / `ACTION_SCREEN_ON`.
- **`lockNow()` éteint l'écran** : on ne l'appelle qu'au début et sur `USER_PRESENT` (l'utilisateur vient de passer son écran de verrouillage). Sur `SCREEN_ON`, on affiche seulement l'écran de blocage par-dessus le verrouillage : sinon l'appel d'urgence serait invisible.
- Android 10+ interdit de lancer une activité depuis l'arrière-plan : la notification du service porte un **intent plein écran** (`USE_FULL_SCREEN_INTENT`) qui affiche `BlockActivity` quand l'écran est verrouillé. Sur Android 14+, l'accueil propose d'autoriser l'affichage plein écran s'il est refusé.
- **Fenêtre superposée** (`SYSTEM_ALERT_WINDOW`, accordé par l'utilisateur, bannière sur l'accueil sinon) : le service affiche l'écran de blocage dans une fenêtre `TYPE_APPLICATION_OVERLAY` (`BlockOverlay`). Une activité se quitte avec Accueil ou Récents ; cette fenêtre, non : toute appli ouverte passe dessous. La saisie du code est intégrée à l'écran, car une boîte de dialogue exige une activité.
- Réglages et l'installateur masquent les fenêtres superposées (anti-tapjacking). Une surveillance (toutes les 0,8 s, écran allumé) ramène alors `BlockActivity` au premier plan ; le droit de superposition autorise ce lancement depuis l'arrière-plan. « Forcer l'arrêt » reste donc hors d'atteinte.
- L'appel d'urgence retire la fenêtre 45 s, puis tant qu'un appel est en cours (`AudioManager.mode`). Risque résiduel accepté : environ 45 s d'usage libre par appui sur le bouton.
- Limite assumée : l'utilisateur peut désactiver l'administrateur dans les réglages. On le détecte (`onDisableRequested` / `onDisabled`), on affiche un avertissement et on journalise.

### 6.2 Mode Forcé — Device Owner + Lock Task (recommandé, sans root)
Activation (une seule fois, appareil sans compte Google) :
```bash
adb install app-release.apk
adb shell dpm set-device-owner dev.couvrefeu/.system.admin.AdminReceiver
```
À T0 :
```kotlin
dpm.setLockTaskPackages(admin, arrayOf(context.packageName, dialerPackage))
dpm.setLockTaskPackages(admin, arrayOf(packageName, dialer, horloge, "com.android.phone", "com.android.server.telecom"))
dpm.setLockTaskFeatures(admin, LOCK_TASK_FEATURE_GLOBAL_ACTIONS or LOCK_TASK_FEATURE_KEYGUARD) // menu power + écran de verrouillage conservé
dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
dpm.addUserRestriction(admin, UserManager.DISALLOW_FACTORY_RESET)
dpm.setUninstallBlocked(admin, context.packageName, true)
if (Build.VERSION.SDK_INT >= 30) dpm.setAutoTimeEnabled(admin, true)
// BlockActivity déclarée avec android:lockTaskMode="if_whitelisted"
```
À la fin : `stopLockTask()`, levée des restrictions temporaires (on garde le blocage de désinstallation tant que le mode est actif).
Sortie du mode Device Owner : bouton dans les Réglages (protégé par le code de secours) → `dpm.clearDeviceOwnerApp(packageName)`.

### 6.3 Mode Extinction — root (expérimental, branche séparée)
```kotlin
val ok = ProcessBuilder("su", "-c", "reboot -p").start().waitFor(15, SECONDS) && exitValue() == 0
if (!ok) fallback.start(block)   // StandardEnforcer
```
- Après un rallumage manuel pendant la plage, c'est le **mode Standard** qui prend le relais : rééteindre en boucle supprimerait l'accès aux appels d'urgence (F-20).
- Le téléphone **ne se rallumera pas tout seul**. À documenter clairement dans l'UI.
- Rooter = déverrouiller le bootloader (effacement complet des données) puis installer Magisk, qui patche l'image de **boot** (pas le bootloader). À faire uniquement sur un appareil de test.
- Du point de vue sécurité, un appareil rooté a une surface d'attaque plus grande : c'est un bon sujet pour ton rapport.

### 6.4 Interface commune
```kotlin
interface Enforcer {
    fun start(block: ActiveBlock)
    fun onScreenOn()
    fun stop(reason: ReleaseReason)
}
```

---

## 7. Sécurité applicative

### 7.1 Manifest durci (extrait, fichier complet dans `app/src/main/AndroidManifest.xml`)
- Pas de permission `INTERNET`.
- `android:allowBackup="false"`, `android:dataExtractionRules`, `android:fullBackupContent="false"`.
- Tous les receivers `exported="false"`, sauf :
  - `AdminReceiver` : exporté **mais** protégé par `android:permission="android.permission.BIND_DEVICE_ADMIN"` (exigé par le système).
  - `BootReceiver` : exporté (pour recevoir `BOOT_COMPLETED`). Dans `onReceive`, on vérifie l'action reçue et on ignore tout le reste.
- `PendingIntent` toujours `FLAG_IMMUTABLE` avec intent explicite.
- `android:usesCleartextTraffic="false"` et `networkSecurityConfig` vide (défense en profondeur).

### 7.2 Code de secours
```kotlin
fun hash(pin: CharArray, salt: ByteArray, iterations: Int = 210_000): ByteArray {
    val spec = PBEKeySpec(pin, salt, iterations, 256)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        .also { spec.clearPassword() }
}
// Comparaison en temps constant : MessageDigest.isEqual(a, b)
```
- Sel de 16 octets (`SecureRandom`), 6 chiffres minimum.
- Anti-force brute : délai exponentiel après 3 échecs (30 s, 1 min, 5 min…), compteur persistant.

### 7.3 Build release
```kotlin
buildTypes {
    release {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        signingConfig = signingConfigs.getByName("release") // alimenté par variables d'environnement en CI
    }
}
```
`proguard-rules.pro` : `-assumenosideeffects class android.util.Log { *; }` pour retirer les logs.

### 7.4 Correspondance OWASP MASVS v2
| Catégorie MASVS | Mesure dans Couvre-Feu | Vérification |
|-----------------|-----------------------|--------------|
| MASVS-STORAGE | Room/DataStore en stockage privé, backup off, aucun secret en clair | MobSF, revue du manifest |
| MASVS-CRYPTO | PBKDF2-HMAC-SHA256, `SecureRandom`, pas de crypto maison | Test unitaire + CodeQL |
| MASVS-AUTH | Code de secours avec limitation des essais | Tests unitaires |
| MASVS-NETWORK | Pas de réseau du tout | Lint : absence de `INTERNET` vérifiée en CI |
| MASVS-PLATFORM | Composants non exportés, intents explicites, PendingIntent immuables | drozer, Lint, test d'intégration |
| MASVS-CODE | Dépendances à jour, SCA, minSdk raisonnable | Dependabot, OSV-Scanner |
| MASVS-RESILIENCE | R8, détection des contournements (heure, admin désactivé) | Tests manuels de recette |
| MASVS-PRIVACY | Aucune donnée personnelle collectée, journal local | Revue, politique de confidentialité |

Le modèle de menaces complet est dans `03-modele-de-menaces.md`.

---

## 8. Chaîne DevSecOps

### 8.1 Vue d'ensemble

```mermaid
flowchart LR
  A[Poste dev\npre-commit :\ngitleaks, ktlint, detekt] --> B[Push / PR]
  B --> C[CI : build\nunit tests\nAndroid Lint]
  C --> D[SAST :\nCodeQL Kotlin\nmobsfscan\ndetekt SARIF]
  C --> E[SCA :\nOSV-Scanner\nDependabot\nGradle wrapper validation]
  D --> F{Security gate\n0 high/critical}
  E --> F
  F -->|OK| G[Merge main\nbranche protégée]
  G --> H[Tag vX.Y.Z]
  H --> I[Release : build signé\nSBOM CycloneDX\nSHA-256\nprovenance SLSA]
  I --> J[GitHub Release]
  J --> K[DAST manuel :\nMobSF dynamique,\ndrozer, Frida]
```

### 8.2 Shift-left — poste de développement
| Outil | Rôle | Fichier |
|-------|------|---------|
| `pre-commit` | Lance les hooks avant chaque commit | `.pre-commit-config.yaml` |
| gitleaks | Bloque les secrets (keystore, mots de passe) | hook |
| ktlint / detekt | Style et code smells Kotlin | hook + `config/detekt/detekt.yml` |
| Commits signés | Signature SSH (`git config gpg.format ssh`) | voir §8.5 |
| Conventional Commits | `feat:`, `fix:`, `sec:` → changelog automatique | convention |

### 8.3 Intégration continue (`.github/workflows/ci.yml`)
Déclenchée à chaque push et pull request :
1. Validation du Gradle Wrapper (contre un `gradle-wrapper.jar` piégé).
2. `./gradlew ktlintCheck lint detekt testDebugUnitTest koverVerify assembleDebug` (Kover échoue sous 70 % de couverture de `domain/`).
3. Upload des rapports SARIF (Lint, detekt) dans l'onglet **Security** de GitHub.
4. mobsfscan (SAST orienté mobile) → SARIF.
5. OSV-Scanner sur `app/gradle.lockfile` (versionné ; la CI échoue s'il n'est pas à jour). **Bloquant** sur les dépendances embarquées dans l'APK (`releaseRuntimeClasspath`, même périmètre que le SBOM) ; **informatif** sur l'outillage de build (Lint, Robolectric, AGP), qui n'est pas livré et que Dependabot maintient.
6. gitleaks sur l'historique complet.
7. Contrôle « pas de permission INTERNET » sur le manifest fusionné.

CodeQL (`codeql.yml`) tourne sur PR + hebdomadaire, langage `java-kotlin`, suite `security-extended`.

### 8.4 Livraison continue (`.github/workflows/release.yml`)
Déclenchée sur un tag `v*` :
1. Décodage du keystore depuis le secret `KEYSTORE_BASE64` (jamais commité).
2. `./gradlew assembleRelease` + `apksigner verify --print-certs`.
3. SBOM CycloneDX (plugin Gradle `org.cyclonedx.bom`), limité au `releaseRuntimeClasspath` : `app/build/reports/bom.json`.
4. `sha256sum` de l'APK et du SBOM.
5. **Attestation de provenance** (`actions/attest-build-provenance`) : quiconque peut vérifier avec `gh attestation verify app-release.apk -R <toi>/couvre-feu`.
6. Création de la GitHub Release avec APK, SBOM, checksums.

Le job de release s'exécute dans un **environment GitHub `release`** avec approbation manuelle requise : c'est le contrôle des quatre yeux, même seul.

### 8.5 Durcissement du dépôt et de la supply chain
| Mesure | Où |
|--------|----|
| Protection de `main` : PR obligatoire, checks CI requis, historique linéaire, commits signés requis | Settings → Rulesets |
| `permissions:` minimales par workflow (`contents: read` par défaut) | chaque workflow |
| Actions épinglées par **SHA de commit** (Dependabot les met à jour) | workflows |
| Dependabot : Gradle + GitHub Actions, hebdomadaire | `.github/dependabot.yml` |
| Secret scanning + push protection | Settings → Code security |
| OpenSSF Scorecard (note de sécurité du dépôt, badge README) | `scorecard.yml` |
| `SECURITY.md` : politique de divulgation | racine |
| `CODEOWNERS` : revue obligatoire sur `.github/` et manifest | `.github/CODEOWNERS` |

### 8.6 Tests de sécurité dynamiques (manuels, pour le rapport)
| Outil | Test | Résultat attendu |
|-------|------|------------------|
| MobSF (Docker, local) | Analyse statique + dynamique de l'APK release | Score ≥ 65, aucune alerte haute |
| drozer | `run app.package.attacksurface dev.couvrefeu` | 1 receiver exporté (Boot) + admin protégé |
| adb | `adb shell am broadcast -a dev.couvrefeu.STOP -n dev.couvrefeu/.system.receiver.BlockReceiver` | Refus (composant non exporté) |
| Frida / objection | Tenter de contourner `EmergencyPinVerifier` | Montre la limite d'un contrôle côté client : à documenter |
| Manuel | Changement d'heure, mode sans échec, désinstallation, redémarrage pendant le blocage | Contournements bloqués en mode Forcé |

### 8.7 Indicateurs suivis
- Délai de correction d'une vulnérabilité de dépendance (Dependabot PR → merge).
- Nombre d'alertes ouvertes dans l'onglet Security.
- Score OpenSSF Scorecard.
- Fréquence de release, taux d'échec du pipeline (version simplifiée des métriques DORA).

---

## 9. Stratégie de tests

| Niveau | Cible | Outils |
|--------|-------|--------|
| Unitaire | `ScheduleCalculator` (passage minuit, chevauchements, changement d'heure été/hiver), `BlockStateMachine`, `EmergencyPinVerifier` | JUnit, kotlinx-coroutines-test |
| Intégration | Room DAO, DataStore, `AlarmScheduler` (Robolectric `ShadowAlarmManager`) | Robolectric |
| UI | Écrans Compose, parcours de création d'une plage | Compose UI Test |
| Instrumenté (CI optionnelle) | Démarrage du blocage sur émulateur | `reactivecircus/android-emulator-runner` |
| Sécurité | voir §8.6 | |

Cas limites à couvrir absolument : plage 23:30 + 8 h (passe minuit) ; passage à l'heure d'été pendant la plage ; plage créée pour une heure déjà passée aujourd'hui (→ demain) ; deux plages adjacentes (fin = début). **Tous couverts.**

### 9.1 État actuel
| Suite | Type | Ce qu'elle vérifie |
|-------|------|--------------------|
| `ScheduleCalculatorTest` (21) | JVM | Minuit, heure d'été/hiver, trou d'heure d'été, jours, report, chevauchements (y compris dimanche → lundi), mode strict |
| `DeadlineTest` (7) | JVM | Changement d'heure, redémarrage avec/sans `BOOT_COUNT`, plafond |
| `BlockStateMachineTest` (13) | JVM | Toutes les transitions du §4 |
| `EmergencyPinVerifierTest` (7) | JVM | PBKDF2 210 000 itérations, sel, format, délai exponentiel |
| `JournalStatsTest` (1) | JVM | Statistiques sur 7 jours glissants |
| `ScheduleRepositoryTest` (8) | Robolectric + Room | Persistance, F-04, F-31, F-32, journal |
| `SettingsStoreTest` (3) | Robolectric + DataStore | Persistance du blocage, du code, du verrouillage |
| `AlarmSchedulerTest` (4) | Robolectric | `setAlarmClock`, repli inexact, intents explicites **immuables**, horloge monotone |
| `BlockCoordinatorTest` (14) | Robolectric | Parcours complets : T0, changement d'heure, code de secours + anti-force brute, fin, redémarrage, report |
| `ManifestSecurityTest` (5) | Robolectric | Pas d'`INTERNET`, composants exportés = launcher + boot + admin, admin protégé, backup off |

83 tests ; couverture de lignes de `domain/` : 99 % (`./gradlew koverHtmlReport`). Les tests instrumentés sur émulateur et la recette manuelle sont décrits dans `06-recette.md`.

---

## 10. Conventions Git

- Branches : `main` (protégée), `feat/*`, `fix/*`, `sec/*`, `experimental/root`.
- Versionnage sémantique, tags `vMAJOR.MINOR.PATCH`, `versionCode` dérivé du tag en CI.
- Chaque PR remplit le template (checklist sécurité incluse).


---

## 11. Écarts et choix de réalisation (v0.1)

| Sujet | Prévu | Réalisé | Raison |
|-------|-------|---------|--------|
| Injection | Hilt | `AppContainer` manuel | Un module, quelques dépendances |
| Réglages | DataStore | DataStore en **stockage device-protected** | Reprise du blocage dès `LOCKED_BOOT_COMPLETED` (ADR 0004) |
| Root | `libsu` | `ProcessBuilder` + commande fixe | Aucune dépendance pour une seule commande |
| Typographie | Space Grotesk + Inter | Space Grotesk embarquée (variable, 137 Ko, OFL) ; texte courant en police système | Inter variable pèse 877 Ko, au-delà de la limite pre-commit de 500 Ko |
| Mode Forcé | App « écran d'accueil persistant » | Non fait : reprise par `BootReceiver` + Lock Task automatique (`lockTaskMode="if_whitelisted"`) | Déclarer `BlockActivity` comme HOME l'exporterait ; risque résiduel documenté (M02) |
| Lock Task | `LOCK_TASK_FEATURE_GLOBAL_ACTIONS` | `+ LOCK_TASK_FEATURE_KEYGUARD` | Sans cela, Android désactive l'écran de verrouillage pendant la plage |
| detekt | Config par défaut | Exceptions Compose (`@Composable` : nommage PascalCase, longueur) | Conventions officielles Compose |
| Vérification Gradle | `verification-metadata.xml` | Non fait | Coût de maintenance élevé avec Dependabot ; lockfile + OSV-Scanner en place |
| Liste d'apps autorisées (F-24, Could) | Configurable | Fixe : numéroteur, urgences, réveil | Reporté en v0.2 |
