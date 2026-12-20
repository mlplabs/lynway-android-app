package org.lynway.wms.core.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.lynway.wms.core.FeatureFlags
import org.lynway.wms.core.ui.theme.ThemeMode
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "lynway_wms_prefs")

@Serializable
data class ServerProfile(
    val id: String = UUID.randomUUID().toString(),
    val serverUrl: String,
    val instanceName: String = "",
    val audience: String = "",
    val token: String = "",
    val userName: String = ""
)

data class ConnectionConfig(
    val activeProfileId: String = "",
    val serverUrl: String = "",
    val instanceName: String = "",
    val audience: String = "",
    val token: String = "",
    val userName: String = ""
)

class AppPreferences(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val PROFILES_JSON = stringPreferencesKey("server_profiles_json")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")

        // Старые ключи для плавной миграции
        val LEGACY_SERVER_URL = stringPreferencesKey("server_url")
        val LEGACY_INSTANCE_NAME = stringPreferencesKey("instance_name")
        val LEGACY_AUDIENCE = stringPreferencesKey("audience")
        val LEGACY_TOKEN = stringPreferencesKey("token")
        val LEGACY_USER_NAME = stringPreferencesKey("user_name")
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val profilesFlow: Flow<List<ServerProfile>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.PROFILES_JSON].orEmpty()
        if (raw.isNotBlank()) {
            runCatching { json.decodeFromString<List<ServerProfile>>(raw) }.getOrDefault(emptyList())
        } else {
            val legacyUrl = prefs[Keys.LEGACY_SERVER_URL].orEmpty()
            if (legacyUrl.isNotBlank()) {
                listOf(
                    ServerProfile(
                        id = "default",
                        serverUrl = legacyUrl,
                        instanceName = prefs[Keys.LEGACY_INSTANCE_NAME].orEmpty(),
                        audience = prefs[Keys.LEGACY_AUDIENCE].orEmpty(),
                        token = prefs[Keys.LEGACY_TOKEN].orEmpty(),
                        userName = prefs[Keys.LEGACY_USER_NAME].orEmpty()
                    )
                )
            } else {
                emptyList()
            }
        }
    }

    val connectionFlow: Flow<ConnectionConfig> = context.dataStore.data.map { prefs ->
        val profiles = parseProfilesFromPrefs(prefs)
        val activeId = prefs[Keys.ACTIVE_PROFILE_ID].orEmpty()
        val active = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()

        if (active != null) {
            ConnectionConfig(
                activeProfileId = active.id,
                serverUrl = active.serverUrl,
                instanceName = active.instanceName,
                audience = active.audience,
                token = active.token,
                userName = active.userName
            )
        } else {
            ConnectionConfig()
        }
    }

    private fun parseProfilesFromPrefs(prefs: androidx.datastore.preferences.core.Preferences): List<ServerProfile> {
        val raw = prefs[Keys.PROFILES_JSON].orEmpty()
        if (raw.isNotBlank()) {
            return runCatching { json.decodeFromString<List<ServerProfile>>(raw) }.getOrDefault(emptyList())
        }
        val legacyUrl = prefs[Keys.LEGACY_SERVER_URL].orEmpty()
        return if (legacyUrl.isNotBlank()) {
            listOf(
                ServerProfile(
                    id = "default",
                    serverUrl = legacyUrl,
                    instanceName = prefs[Keys.LEGACY_INSTANCE_NAME].orEmpty(),
                    audience = prefs[Keys.LEGACY_AUDIENCE].orEmpty(),
                    token = prefs[Keys.LEGACY_TOKEN].orEmpty(),
                    userName = prefs[Keys.LEGACY_USER_NAME].orEmpty()
                )
            )
        } else {
            emptyList()
        }
    }

    suspend fun getConnectionSync(): ConnectionConfig = connectionFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    /**
     * Добавляет новый профиль или обновляет существующий (по совпадению url + audience),
     * и делает его активным.
     */
    suspend fun saveServerConfig(
        url: String,
        instanceName: String = "",
        audience: String = "",
        forceNew: Boolean = false
    ): Boolean {
        val cleanUrl = url.trim().trimEnd('/')
        if (cleanUrl.isBlank()) return false

        context.dataStore.edit { prefs ->
            val list = parseProfilesFromPrefs(prefs).toMutableList()
            val existingIdx = if (forceNew) {
                -1
            } else {
                list.indexOfFirst {
                    it.serverUrl.equals(cleanUrl, ignoreCase = true) &&
                            (audience.isBlank() || it.audience == audience)
                }
            }

            val targetId = if (existingIdx >= 0) {
                val old = list[existingIdx]
                list[existingIdx] = old.copy(
                    serverUrl = cleanUrl,
                    instanceName = instanceName.ifBlank { old.instanceName },
                    audience = audience.ifBlank { old.audience }
                )
                old.id
            } else {
                val limit = FeatureFlags.COUNT_PROFILES_LIMIT
                if (limit > 0 && list.size >= limit) {
                    return@edit // Прерываем сохранение, isSaved остаётся false
                }
                val created = ServerProfile(
                    serverUrl = cleanUrl,
                    instanceName = instanceName,
                    audience = audience
                )
                list.add(created)
                created.id
            }

            prefs[Keys.PROFILES_JSON] = json.encodeToString(list)
            prefs[Keys.ACTIVE_PROFILE_ID] = targetId
        }

        return true
    }

    suspend fun updateActiveProfileInfo(instanceName: String, audience: String) {
        context.dataStore.edit { prefs ->
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: return@edit
            val list = parseProfilesFromPrefs(prefs).toMutableList()
            val idx = list.indexOfFirst { it.id == activeId }
            if (idx >= 0) {
                val old = list[idx]
                list[idx] = old.copy(
                    instanceName = instanceName.ifBlank { old.instanceName },
                    audience = audience.ifBlank { old.audience }
                )
                prefs[Keys.PROFILES_JSON] = json.encodeToString(list)
            }
        }
    }

    suspend fun selectProfile(profileId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun deleteProfile(profileId: String) {
        context.dataStore.edit { prefs ->
            val updated = parseProfilesFromPrefs(prefs).filterNot { it.id == profileId }
            prefs[Keys.PROFILES_JSON] = json.encodeToString(updated)
            if (prefs[Keys.ACTIVE_PROFILE_ID] == profileId) {
                prefs[Keys.ACTIVE_PROFILE_ID] = updated.firstOrNull()?.id.orEmpty()
            }
        }
    }

    suspend fun saveSession(token: String, userName: String) {
        context.dataStore.edit { prefs ->
            val list = parseProfilesFromPrefs(prefs).toMutableList()
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID].orEmpty()
            val idx = list.indexOfFirst { it.id == activeId }.let { if (it >= 0) it else 0 }
            if (idx in list.indices) {
                list[idx] = list[idx].copy(token = token, userName = userName)
                prefs[Keys.PROFILES_JSON] = json.encodeToString(list)
            }
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            val list = parseProfilesFromPrefs(prefs).toMutableList()
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID].orEmpty()
            val idx = list.indexOfFirst { it.id == activeId }.let { if (it >= 0) it else 0 }
            if (idx in list.indices) {
                list[idx] = list[idx].copy(token = "", userName = "")
                prefs[Keys.PROFILES_JSON] = json.encodeToString(list)
            }
        }
    }
}
