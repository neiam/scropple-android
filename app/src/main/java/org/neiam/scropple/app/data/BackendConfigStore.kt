package org.neiam.scropple.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Stores backend configs (which include credentials) in EncryptedSharedPreferences.
 * Exposes the list as a [StateFlow] so the UI and registry react to changes.
 */
class BackendConfigStore(context: Context) {

    private val prefs: SharedPreferences = run {
        val key = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "scropple_backends",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val _configs = MutableStateFlow(load())
    val configs: StateFlow<List<BackendConfig>> = _configs

    private fun load(): List<BackendConfig> =
        prefs.getString(KEY, null)?.let {
            runCatching { json.decodeFromString<List<BackendConfig>>(it) }.getOrNull()
        } ?: emptyList()

    fun upsert(config: BackendConfig) {
        val next = _configs.value.filter { it.id != config.id } + config
        persist(next)
    }

    fun remove(id: String) = persist(_configs.value.filter { it.id != id })

    private fun persist(list: List<BackendConfig>) {
        prefs.edit().putString(KEY, json.encodeToString(list)).apply()
        _configs.value = list
    }

    private companion object {
        const val KEY = "configs"
    }
}
