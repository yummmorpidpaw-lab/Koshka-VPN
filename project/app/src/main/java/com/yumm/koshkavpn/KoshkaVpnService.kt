package com.yumm.koshkavpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import org.json.JSONArray
import org.json.JSONObject

class KoshkaVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    private var tunInterface: ParcelFileDescriptor? = null
    private var commandServer: CommandServer? = null
    private var serverThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        val options = SetupOptions()
        options.basePath = filesDir.absolutePath
        options.workingPath = cacheDir.absolutePath
        options.tempPath = cacheDir.absolutePath
        Libbox.setup(options)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_CONNECT
        return when (action) {
            ACTION_DISCONNECT -> {
                stopTunnel()
                stopSelf()
                START_NOT_STICKY
            }
            else -> {
                startForegroundNotification()
                startTunnel()
                START_STICKY
            }
        }
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(channel)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_vpn_ic)
            .setContentTitle(getString(R.string.notif_title_connected))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTunnel() {
        try {
            val config = RemoteConfigManager(this).cached()
            val tunFd = buildTunInterface()
            if (tunFd == null) {
                stopTunnel()
                stopSelf()
                return
            }
            tunInterface = tunFd

            val singBoxConfig = buildSingBoxConfig(config)
            val server = Libbox.newCommandServer(this, this)
            commandServer = server
            serverThread = Thread {
                try {
                    server.start()
                    server.startOrReloadService(singBoxConfig, null)
                } catch (e: Exception) {
                    android.util.Log.e(TAG, "libbox server failed", e)
                    setError(e.message ?: "libbox failed")
                }
            }.also { it.start() }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "failed to start tunnel", e)
            stopTunnel()
            stopSelf()
        }
    }

    private fun buildTunInterface(): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession("Koshka VPN")
            .addAddress(TUN_ADDRESS, TUN_PREFIX)
            .addDnsServer(DNS_SERVER)
            .setMtu(MTU)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .setBlocking(true)
        // Loop prevention: our own upstream proxy traffic must bypass the TUN.
        try {
            builder.addDisallowedApplication(packageName)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "failed to exclude own package", e)
            return null
        }
        return builder.establish()
    }

    private fun buildSingBoxConfig(config: KoshkaConfig): String {
        val outbound = JSONObject().apply {
            put("type", "http")
            put("tag", "koshka-proxy")
            put("server", config.host)
            put("server_port", config.port)
            put("tls", JSONObject().put("enabled", true))
        }

        val outbounds = JSONArray().put(outbound)
        val tun = JSONObject().apply {
            put("tag", "tun-in")
            put("type", "tun")
            put("interface_name", "koshka0")
            put("inet4_address", "$TUN_ADDRESS/$TUN_PREFIX")
            put("mtu", MTU)
            put("auto_route", false)
            put("strict_route", false)
            put("stack", "system")
        }
        val inbounds = JSONArray().put(tun)

        val routeRule = JSONObject().apply {
            put("inbound", JSONArray().put("tun-in"))
            put("outbound", "koshka-proxy")
        }
        val route = JSONObject().apply {
            put("rules", JSONArray().put(routeRule))
            put("final", "koshka-proxy")
            put("auto_detect_interface", true)
        }

        val root = JSONObject().apply {
            put("log", JSONObject().put("level", "info"))
            put("inbounds", inbounds)
            put("outbounds", outbounds)
            put("route", route)
        }
        return root.toString()
    }

    private fun stopTunnel() {
        try {
            commandServer?.closeService()
            commandServer?.close()
        } catch (_: Exception) {
        }
        commandServer = null
        serverThread?.interrupt()
        serverThread = null
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    // ---- PlatformInterface -------------------------------------------------

    override fun openTun(options: TunOptions?): Int {
        val fd = tunInterface?.detachFd() ?: throw IllegalStateException("TUN interface is closed")
        return fd
    }

    override fun autoDetectInterfaceControl(fd: Int) {
        protect(fd)
    }

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun sendNotification(notification: io.nekohasekai.libbox.Notification?) {
        // Foreground notification is owned by this service.
    }

    override fun getSystemProxyStatus(): SystemProxyStatus {
        val status = SystemProxyStatus()
        status.available = false
        status.enabled = false
        return status
    }

    override fun setSystemProxyEnabled(enabled: Boolean) {}

    override fun localDNSTransport(): io.nekohasekai.libbox.LocalDNSTransport? = null

    override fun systemCertificates(): io.nekohasekai.libbox.StringIterator? = null

    override fun readWIFIState(): io.nekohasekai.libbox.WIFIState? = null

    override fun getInterfaces(): io.nekohasekai.libbox.NetworkInterfaceIterator {
        val list = ArrayList<io.nekohasekai.libbox.NetworkInterface>()
        val connectivity = getSystemService(android.net.ConnectivityManager::class.java)
        val dnsServers = ArrayList<String>()
        for (network in connectivity.allNetworks) {
            val caps = connectivity.getNetworkCapabilities(network) ?: continue
            if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            val link = connectivity.getLinkProperties(network) ?: continue
            for (dns in link.dnsServers) {
                dnsServers.add(dns.hostAddress ?: continue)
            }
            val ni = io.nekohasekai.libbox.NetworkInterface()
            ni.name = link.interfaceName ?: continue
            ni.index = networkIndex(link.interfaceName)
            ni.mtu = MTU
            val addresses = ArrayList<String>()
            for (la in link.linkAddresses) {
                addresses.add(la.address.hostAddress ?: continue)
            }
            ni.addresses = StringIteratorWrapper(addresses)
            ni.dnsServer = StringIteratorWrapper(dnsServers)
            ni.metered = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED).not()
            list.add(ni)
        }
        return NetworkInterfaceIteratorWrapper(list)
    }

    private fun networkIndex(name: String?): Int {
        return try {
            java.net.NetworkInterface.getByName(name)?.index ?: 0
        } catch (_: Exception) {
            0
        }
    }

    override fun includeAllNetworks(): Boolean = false

    override fun underNetworkExtension(): Boolean = false

    override fun useProcFS(): Boolean = false

    override fun clearDNSCache() {}

    override fun closeDefaultInterfaceMonitor(listener: io.nekohasekai.libbox.InterfaceUpdateListener?) {}

    override fun startDefaultInterfaceMonitor(listener: io.nekohasekai.libbox.InterfaceUpdateListener?) {}

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String?,
        sourcePort: Int,
        destinationAddress: String?,
        destinationPort: Int,
    ): io.nekohasekai.libbox.ConnectionOwner? = null

    // ---- CommandServerHandler ----------------------------------------------

    override fun serviceReload() {}

    override fun serviceStop() {
        stopTunnel()
        stopSelf()
    }

    override fun writeDebugMessage(message: String?) {
        android.util.Log.d(TAG, message ?: "")
    }

    // ---- helpers ------------------------------------------------------------

    private class StringIteratorWrapper(
        private val items: List<String>,
    ) : io.nekohasekai.libbox.StringIterator {
        private var index = 0
        override fun len(): Int = items.size
        override fun hasNext(): Boolean = index < items.size
        override fun next(): String = items[index++]
    }

    private class NetworkInterfaceIteratorWrapper(
        private val items: List<io.nekohasekai.libbox.NetworkInterface>,
    ) : io.nekohasekai.libbox.NetworkInterfaceIterator {
        private var index = 0
        override fun len(): Int = items.size
        override fun hasNext(): Boolean = index < items.size
        override fun next(): io.nekohasekai.libbox.NetworkInterface = items[index++]
    }

    companion object {
        private const val TAG = "KoshkaVpn"
        private const val CHANNEL_ID = "koshka_vpn"
        private const val NOTIFICATION_ID = 1

        const val ACTION_CONNECT = "com.yumm.koshkavpn.CONNECT"
        const val ACTION_DISCONNECT = "com.yumm.koshkavpn.DISCONNECT"

        private const val TUN_ADDRESS = "172.19.0.1"
        private const val TUN_PREFIX = 30
        private const val DNS_SERVER = "8.8.8.8"
        private const val MTU = 1500
    }
}