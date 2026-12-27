package com.example.data.security

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.cinovaDataStore: DataStore<Preferences> by preferencesDataStore(name = "cinova_session_store")

data class LocalSessionInfo(
    val deviceId: String,
    val deviceName: String,
    val usernameLower: String?,
    val sessionId: String?,
)

class DeviceSessionStore(private val context: Context) {
    private val keyDeviceId = stringPreferencesKey("device_id")
    private val keyUsername = stringPreferencesKey("active_username_lower")
    private val keySessionId = stringPreferencesKey("active_session_id")

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.cinovaDataStore.data.first()
        val existing = prefs[keyDeviceId]
        if (!existing.isNullOrBlank()) return existing
        val generated = "dev_" + UUID.randomUUID().toString().replace("-", "")
        context.cinovaDataStore.edit { it[keyDeviceId] = generated }
        return generated
    }

    fun getDeviceName(): String {
        val m = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() }.orEmpty()
        val model = Build.MODEL.orEmpty()
        val name = if (model.startsWith(m, ignoreCase = true)) model else "$m $model".trim()
        return name.ifBlank { "Android Device" }.take(100)
    }

    suspend fun readSession(): LocalSessionInfo {
        val deviceId = getOrCreateDeviceId()
        val prefs = context.cinovaDataStore.data.first()
        return LocalSessionInfo(
            deviceId = deviceId,
            deviceName = getDeviceName(),
            usernameLower = prefs[keyUsername],
            sessionId = prefs[keySessionId],
        )
    }

    suspend fun saveSession(usernameLower: String, sessionId: String) {
        context.cinovaDataStore.edit {
            it[keyUsername] = usernameLower
            it[keySessionId] = sessionId
        }
    }

    suspend fun clearSession() {
        context.cinovaDataStore.edit {
            it.remove(keyUsername)
            it.remove(keySessionId)
        }
    }
}
