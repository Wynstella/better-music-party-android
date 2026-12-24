package com.wynstella.musicparty.core.network

import android.content.Context
import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 持久化 CookieJar：
 * 1. 复用于 Retrofit REST API、SignalR LongPolling 与 Media3 /musicproxy 音频流；
 * 2. 自动持久化到 SharedPreferences，保留 ASP.NET Core 签发的 10 年访客身份 Cookie；
 * 3. 同步写入 Android WebView CookieManager，使站内听歌报告/画像页免登录直通。
 */
class RoomCookieJar(context: Context) : CookieJar {

    private val prefs = context.getSharedPreferences("music_party_cookies", Context.MODE_PRIVATE)
    private val store = ConcurrentHashMap<String, MutableMap<String, Cookie>>()

    init {
        restoreFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val hostMap = store.getOrPut(url.host) { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        for (cookie in cookies) {
            if (cookie.expiresAt < now) {
                hostMap.remove(cookie.name)
            } else {
                hostMap[cookie.name] = cookie
            }
        }
        persistHost(url.host, hostMap)
        syncToWebView(url.toString(), cookies)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val hostMap = store[url.host] ?: return emptyList()
        val valid = mutableListOf<Cookie>()
        val expiredKeys = mutableListOf<String>()
        for ((name, cookie) in hostMap) {
            if (cookie.expiresAt < now) {
                expiredKeys.add(name)
            } else if (cookie.matches(url)) {
                valid.add(cookie)
            }
        }
        if (expiredKeys.isNotEmpty()) {
            expiredKeys.forEach { hostMap.remove(it) }
            persistHost(url.host, hostMap)
        }
        return valid
    }

    fun syncAllToWebView(baseUrl: String) {
        val httpUrl = runCatching {
            okhttp3.HttpUrl.Builder()
                .scheme(if (baseUrl.startsWith("https")) "https" else "http")
                .host(android.net.Uri.parse(baseUrl).host ?: return)
                .build()
        }.getOrNull() ?: return
        val cookies = store[httpUrl.host]?.values?.toList().orEmpty()
        syncToWebView(baseUrl, cookies)
    }

    fun clearHost(host: String) {
        store.remove(host)
        prefs.edit().remove("host_$host").apply()
    }

    private fun syncToWebView(url: String, cookies: List<Cookie>) {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookies.forEach { cookie ->
                cm.setCookie(url, cookie.toString())
            }
            cm.flush()
        }
    }

    private fun persistHost(host: String, hostMap: Map<String, Cookie>) {
        val serialized = hostMap.values.joinToString("\n") { c ->
            listOf(
                c.name,
                c.value,
                c.expiresAt.toString(),
                c.domain,
                c.path,
                c.secure.toString(),
                c.httpOnly.toString(),
                c.hostOnly.toString()
            ).joinToString("\t")
        }
        prefs.edit().putString("host_$host", serialized).apply()
    }

    private fun restoreFromPrefs() {
        val now = System.currentTimeMillis()
        for ((key, raw) in prefs.all) {
            if (!key.startsWith("host_") || raw !is String || raw.isBlank()) continue
            val host = key.removePrefix("host_")
            val hostMap = ConcurrentHashMap<String, Cookie>()
            raw.lineSequence().forEach { line ->
                val parts = line.split("\t")
                if (parts.size >= 8) {
                    val expiresAt = parts[2].toLongOrNull() ?: return@forEach
                    if (expiresAt < now) return@forEach
                    val builder = Cookie.Builder()
                        .name(parts[0])
                        .value(parts[1])
                        .expiresAt(expiresAt)
                        .path(parts[4])
                    if (parts[7].toBoolean()) builder.hostOnlyDomain(parts[3]) else builder.domain(parts[3])
                    if (parts[5].toBoolean()) builder.secure()
                    if (parts[6].toBoolean()) builder.httpOnly()
                    hostMap[parts[0]] = builder.build()
                }
            }
            if (hostMap.isNotEmpty()) {
                store[host] = hostMap
            }
        }
    }
}
