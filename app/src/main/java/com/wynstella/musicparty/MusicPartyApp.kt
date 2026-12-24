package com.wynstella.musicparty

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.wynstella.musicparty.core.network.RoomCookieJar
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

    lateinit var okHttpClient: OkHttpClient
        private set

    lateinit var usbDacManager: UsbDacExclusiveManager
        private set

    override fun onCreate() {
        super.onCreate()
        MusicPartyFonts.initialize(this)
        cookieJar = RoomCookieJar(this)
        preferences = RoomPreferences(this)
        okHttpClient = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
        usbDacManager = UsbDacExclusiveManager(this).apply {
            start()
            setExclusiveEnabled(preferences.isUsbDacExclusiveEnabled())
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .crossfade(true)
            .build()
    }
}
