package dev.couvrefeu.system

import android.Manifest
import android.content.pm.ComponentInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Test de non-régression de la surface d'attaque (NF-S01, NF-S02, NF-S03 ; menaces M05, M07, M09, M10).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ManifestSecurityTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Suppress("DEPRECATION")
    private val info = context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES or
            PackageManager.GET_PERMISSIONS
    )

    @Test
    fun `aucune permission reseau`() {
        assertFalse(info.requestedPermissions.orEmpty().contains(Manifest.permission.INTERNET))
    }

    @Test
    fun `seuls le launcher, le boot et l'admin sont exportes`() {
        val components: List<ComponentInfo> =
            info.activities.orEmpty().toList() + info.receivers.orEmpty().toList() + info.services.orEmpty().toList()
        val exported = components
            .filter { it.exported && it.name.startsWith("dev.couvrefeu.") }
            .map { it.name.substringAfterLast('.') }
            .toSet()
        assertEquals(setOf("MainActivity", "BootReceiver", "AdminReceiver"), exported)
    }

    @Test
    fun `tout recepteur exporte par une bibliotheque est protege par une permission`() {
        info.receivers.orEmpty()
            .filter { it.exported && !it.name.startsWith("dev.couvrefeu.") }
            .forEach { assertNotNull("${it.name} exporté sans permission", it.permission) }
    }

    @Test
    fun `le recepteur admin est reserve au systeme`() {
        val admin = info.receivers.orEmpty().single { it.name.endsWith("AdminReceiver") }
        assertEquals(Manifest.permission.BIND_DEVICE_ADMIN, admin.permission)
    }

    @Test
    fun `sauvegarde desactivee`() {
        assertEquals(0, context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
