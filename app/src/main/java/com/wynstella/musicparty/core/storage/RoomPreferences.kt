package com.wynstella.musicparty.core.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.wynstella.musicparty.core.model.AudioQuality
import com.wynstella.musicparty.core.model.DisplayPrefs
import com.wynstella.musicparty.core.model.SavedRoom

class RoomPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("music_party_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getLastRoomUrl(): String = prefs.getString("last_room_url", "") ?: ""

    fun setLastRoomUrl(url: String) {
        prefs.edit().putString("last_room_url", url).apply()
    }

    fun getSavedRooms(): List<SavedRoom> {
        val raw = prefs.getString("saved_rooms", null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<SavedRoom>>() {}.type
            gson.fromJson<List<SavedRoom>>(raw, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun saveRoom(url: String, label: String = "") {
        val existing = getSavedRooms().filterNot { it.url == url }.toMutableList()
        val display = label.ifBlank {
            runCatching { android.net.Uri.parse(url).host ?: url }.getOrDefault(url)
        }
        existing.add(0, SavedRoom(url = url, label = display, lastConnectedMs = System.currentTimeMillis()))
        prefs.edit().putString("saved_rooms", gson.toJson(existing.take(8))).apply()
    }

    fun removeRoom(url: String) {
        val updated = getSavedRooms().filterNot { it.url == url }
        prefs.edit().putString("saved_rooms", gson.toJson(updated)).apply()
    }

    fun isForceLongPolling(): Boolean = prefs.getBoolean("force_long_polling", true)

    fun setForceLongPolling(enabled: Boolean) {
        prefs.edit().putBoolean("force_long_polling", enabled).apply()
    }

    fun isTrustSelfSignedCert(): Boolean = prefs.getBoolean("trust_self_signed_cert", true)

    fun setTrustSelfSignedCert(enabled: Boolean) {
        prefs.edit().putBoolean("trust_self_signed_cert", enabled).apply()
    }

    fun getAccentPresetHex(): String = prefs.getString("accent_preset", "#24997a") ?: "#24997a"

    fun setAccentPresetHex(hex: String) {
        prefs.edit().putString("accent_preset", hex).apply()
    }

    fun getDarkModeOverride(): Boolean? {
        return if (!prefs.contains("dark_mode_override")) null
        else prefs.getBoolean("dark_mode_override", true)
    }

    fun setDarkModeOverride(dark: Boolean?) {
        if (dark == null) prefs.edit().remove("dark_mode_override").apply()
        else prefs.edit().putBoolean("dark_mode_override", dark).apply()
    }

    fun getAudioQuality(): AudioQuality {
        val raw = prefs.getString("audio_quality", AudioQuality.LOSSLESS.value)
        return AudioQuality.entries.firstOrNull { it.value == raw } ?: AudioQuality.LOSSLESS
    }

    fun setAudioQuality(quality: AudioQuality) {
        prefs.edit().putString("audio_quality", quality.value).apply()
    }

    fun isUsbDacExclusiveEnabled(): Boolean = prefs.getBoolean("usb_dac_exclusive", false)

    fun setUsbDacExclusiveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("usb_dac_exclusive", enabled).apply()
    }

    fun getDisplayPrefs(): DisplayPrefs {
        val raw = prefs.getString("display_prefs_v1", null) ?: return DisplayPrefs()
        return runCatching { gson.fromJson(raw, DisplayPrefs::class.java) ?: DisplayPrefs() }
            .getOrDefault(DisplayPrefs())
    }

    fun saveDisplayPrefs(dp: DisplayPrefs) {
        prefs.edit().putString("display_prefs_v1", gson.toJson(dp)).apply()
    }

    fun getRecentSearches(): List<String> {
        val raw = prefs.getString("recent_searches_v1", null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun addRecentSearch(keyword: String): List<String> {
        val clean = keyword.trim()
        if (clean.isBlank()) return getRecentSearches()
        val updated = (listOf(clean) + getRecentSearches().filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        prefs.edit().putString("recent_searches_v1", gson.toJson(updated)).apply()
        return updated
    }

    fun clearRecentSearches() {
        prefs.edit().remove("recent_searches_v1").apply()
    }
}
