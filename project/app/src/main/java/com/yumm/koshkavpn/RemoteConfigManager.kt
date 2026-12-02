package com.yumm.koshkavpn

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class KoshkaConfig(
    val host: String,
    val port: Int,
    val serverName: String,
) {
    companion object {
        val DEFAULT = KoshkaConfig(
            host = "06h2vpug3kjf20hul8uc4mptlrg7lhkb99elvmclh5c1i0n3hlust69318.by-us-fmt-5-edge-0.bringyour.com",
            port = 7173,
            serverName = "US Edge Node",
        )
    }
}

class RemoteConfigManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun cached(): KoshkaConfig {
        val host = prefs.getString(KEY_HOST, null) ?: return KoshkaConfig.DEFAULT
        val port = prefs.getInt(KEY_PORT, KoshkaConfig.DEFAULT.port)
        val name = prefs.getString(KEY_NAME, KoshkaConfig.DEFAULT.serverName) ?: KoshkaConfig.DEFAULT.serverName
        return KoshkaConfig(host = host, port = port, serverName = name)
    }

    suspend fun refresh(): KoshkaConfig = withContext(Dispatchers.IO) {
        val fetched = fetchRemote()
        val config = fetched ?: cached()
        config
    }

    private fun fetchRemote(): KoshkaConfig? {
        val request = try {
            Request.Builder()
                .url(CONFIG_URL)
                .header("Cache-Control", "no-cache")
                .build()
        } catch (_: IllegalArgumentException) {
            return null
        }
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val host = json.optString("host", "").trim()
                if (host.isEmpty()) return null
                val port = json.optInt("port", KoshkaConfig.DEFAULT.port).let {
                    if (it in 1..65535) it else KoshkaConfig.DEFAULT.port
                }
                val name = json.optString("server_name", KoshkaConfig.DEFAULT.serverName)
                    .ifBlank { KoshkaConfig.DEFAULT.serverName }
                val config = KoshkaConfig(host = host, port = port, serverName = name)
                persist(config)
                config
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun persist(config: KoshkaConfig) {
        prefs.edit()
            .putString(KEY_HOST, config.host)
            .putInt(KEY_PORT, config.port)
            .putString(KEY_NAME, config.serverName)
            .putLong(KEY_FETCHED_AT, System.currentTimeMillis())
            .apply()
    }

    companion object {
        const val CONFIG_URL =
            "https://raw.githubusercontent.com/yummorpidpaw-lab/koshka-vpn/main/config.json"
        private const val PREFS_NAME = "koshka_remote_config"
        private const val KEY_HOST = "host"
        private const val KEY_PORT = "port"
        private const val KEY_NAME = "server_name"
        private const val KEY_FETCHED_AT = "fetched_at"
    }
}
