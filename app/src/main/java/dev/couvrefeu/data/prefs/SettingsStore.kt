package dev.couvrefeu.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.couvrefeu.domain.PinHash
import dev.couvrefeu.domain.model.ActiveBlock
import dev.couvrefeu.domain.model.AppTheme
import dev.couvrefeu.domain.model.Deadline
import dev.couvrefeu.domain.model.EnforcementMode
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class AppSettings(
    val mode: EnforcementMode = EnforcementMode.STANDARD,
    val warningMinutes: Int = DEFAULT_WARNING_MINUTES,
    val pin: PinHash? = null,
    val failedAttempts: Int = 0,
    val lockout: Deadline? = null,
    val activeBlock: ActiveBlock? = null,
    val theme: AppTheme = AppTheme.LIGHT
) {
    companion object {
        const val DEFAULT_WARNING_MINUTES = 5
    }
}

/**
 * Réglages et blocage en cours, dans le stockage **device-protected** : lisible dès
 * LOCKED_BOOT_COMPLETED pour reprendre un blocage avant le premier déverrouillage (menace M02).
 * Ne contient aucun secret en clair : le code de secours y est un hachage PBKDF2 salé.
 */
class SettingsStore(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun setMode(mode: EnforcementMode) = dataStore.edit { it[K.MODE] = mode.name }

    suspend fun setTheme(theme: AppTheme) = dataStore.edit { it[K.THEME] = theme.name }

    suspend fun setWarningMinutes(minutes: Int) = dataStore.edit { it[K.WARNING] = minutes }

    suspend fun setPin(pin: PinHash) = dataStore.edit {
        it[K.PIN_HASH] = b64(pin.hash)
        it[K.PIN_SALT] = b64(pin.salt)
        it[K.PIN_ITERATIONS] = pin.iterations
        it[K.FAILED] = 0
        clearDeadline(it, K.LOCK_PREFIX)
    }

    suspend fun recordFailure(failedAttempts: Int, lockout: Deadline?) = dataStore.edit {
        it[K.FAILED] = failedAttempts
        if (lockout != null) writeDeadline(it, K.LOCK_PREFIX, lockout) else clearDeadline(it, K.LOCK_PREFIX)
    }

    suspend fun resetFailures() = dataStore.edit {
        it[K.FAILED] = 0
        clearDeadline(it, K.LOCK_PREFIX)
    }

    suspend fun setActiveBlock(block: ActiveBlock?) = dataStore.edit {
        if (block == null) {
            it.remove(K.BLOCK_SCHEDULE)
            it.remove(K.BLOCK_START_WALL)
            it.remove(K.BLOCK_MODE)
            clearDeadline(it, K.BLOCK_PREFIX)
        } else {
            it[K.BLOCK_SCHEDULE] = block.scheduleId
            it[K.BLOCK_START_WALL] = block.startWall
            it[K.BLOCK_MODE] = block.mode.name
            writeDeadline(it, K.BLOCK_PREFIX, block.deadline)
        }
    }

    private fun read(p: Preferences): AppSettings {
        val pin = p[K.PIN_HASH]?.let { hash ->
            PinHash(unb64(hash), unb64(p[K.PIN_SALT].orEmpty()), p[K.PIN_ITERATIONS] ?: 0)
        }
        val block = p[K.BLOCK_SCHEDULE]?.let { id ->
            readDeadline(p, K.BLOCK_PREFIX)?.let { deadline ->
                ActiveBlock(id, p[K.BLOCK_START_WALL] ?: 0, deadline, modeOf(p[K.BLOCK_MODE]))
            }
        }
        return AppSettings(
            mode = modeOf(p[K.MODE]),
            warningMinutes = p[K.WARNING] ?: AppSettings.DEFAULT_WARNING_MINUTES,
            pin = pin,
            failedAttempts = p[K.FAILED] ?: 0,
            lockout = readDeadline(p, K.LOCK_PREFIX),
            activeBlock = block,
            theme = AppTheme.entries.firstOrNull { it.name == p[K.THEME] } ?: AppTheme.LIGHT
        )
    }

    private object K {
        val MODE = stringPreferencesKey("enforcementMode")
        val WARNING = intPreferencesKey("warningMinutes")
        val THEME = stringPreferencesKey("theme")
        val PIN_HASH = stringPreferencesKey("pinHash")
        val PIN_SALT = stringPreferencesKey("pinSalt")
        val PIN_ITERATIONS = intPreferencesKey("pinIterations")
        val FAILED = intPreferencesKey("pinFailedAttempts")
        val BLOCK_SCHEDULE = longPreferencesKey("activeBlockSchedule")
        val BLOCK_START_WALL = longPreferencesKey("activeBlockStartWall")
        val BLOCK_MODE = stringPreferencesKey("activeBlockMode")
        const val BLOCK_PREFIX = "activeBlock"
        const val LOCK_PREFIX = "pinLockout"
    }

    companion object {
        private const val FILE_NAME = "settings"

        fun create(context: Context): SettingsStore {
            val deviceProtected = context.createDeviceProtectedStorageContext()
            return SettingsStore(
                PreferenceDataStoreFactory.create { deviceProtected.preferencesDataStoreFile(FILE_NAME) }
            )
        }

        private fun modeOf(name: String?): EnforcementMode =
            EnforcementMode.entries.firstOrNull { it.name == name } ?: EnforcementMode.STANDARD

        private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

        private fun unb64(text: String): ByteArray = Base64.getDecoder().decode(text)

        private fun keys(prefix: String) = listOf(
            longPreferencesKey("${prefix}StartElapsed"),
            longPreferencesKey("${prefix}EndElapsed"),
            longPreferencesKey("${prefix}EndWall")
        ) to intPreferencesKey("${prefix}BootCount")

        private fun writeDeadline(p: MutablePreferences, prefix: String, d: Deadline) {
            val (longs, boot) = keys(prefix)
            p[longs[0]] = d.startElapsed
            p[longs[1]] = d.endElapsed
            p[longs[2]] = d.endWall
            p[boot] = d.bootCount
        }

        private fun clearDeadline(p: MutablePreferences, prefix: String) {
            val (longs, boot) = keys(prefix)
            longs.forEach { p.remove(it) }
            p.remove(boot)
        }

        private fun readDeadline(p: Preferences, prefix: String): Deadline? {
            val (longs, boot) = keys(prefix)
            val values = longs.map { p[it] ?: return null }
            return Deadline(values[0], values[1], values[2], p[boot] ?: -1)
        }
    }
}
