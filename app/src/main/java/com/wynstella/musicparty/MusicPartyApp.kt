package com.wynstella.musicparty

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.wynstella.musicparty.core.network.RoomCookieJar
import com.wynstella.musicparty.core.network.TlsHelper
import com.wynstella.musicparty.core.signalr.MusicHubClient
import com.wynstella.musicparty.core.storage.RoomPreferences
import com.wynstella.musicparty.player.UsbDacExclusiveManager
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MusicPartyApp : Application(), ImageLoaderFactory {

    lateinit var cookieJar: RoomCookieJar
        private set

    lateinit var preferences: RoomPreferences
        private set

    @Volatile
    lateinit var okHttpClient: OkHttpClient
        private set

    lateinit var hubClient: MusicHubClient
        private set

    lateinit var usbDacManager: UsbDacExclusiveManager
        private set

    private var connectivityManager: ConnectivityManager? = null
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            hubClient.wakeAndResyncNow("network_available")
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                hubClient.wakeAndResyncNow("network_caps")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        MusicPartyFonts.initialize(this)
        cookieJar = RoomCookieJar(this)
        preferences = RoomPreferences(this)
        rebuildHttpClient(preferences.isTrustSelfSignedCert())
        hubClient = MusicHubClient(cookieJar)
        usbDacManager = UsbDacExclusiveManager(this).apply {
            start()
            setExclusiveEnabled(preferences.isUsbDacExclusiveEnabled())
        }
        registerNetworkMonitor()
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            connectivityManager = cm
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
        }
    }

    fun rebuildHttpClient(trustSelfSigned: Boolean) {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
        TlsHelper.applyIfEnabled(builder, trustSelfSigned)
        okHttpClient = builder.build()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { okHttpClient }
            .crossfade(true)
            .build()
    }
}
