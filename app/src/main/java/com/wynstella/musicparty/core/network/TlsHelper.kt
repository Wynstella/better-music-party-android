package com.wynstella.musicparty.core.network

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * 供自建听歌房 / SakuraFrp 穿透场景使用的可选 TLS 宽容配置：
 * 解决自签名证书或缺少中间证书链时 Android OkHttp 报
 * CertPathValidatorException: Trust anchor for certification path not found 的问题。
 */
object TlsHelper {

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private val trustAllManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    fun applyIfEnabled(builder: OkHttpClient.Builder, trustSelfSigned: Boolean): OkHttpClient.Builder {
        if (!trustSelfSigned) return builder
        return runCatching {
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf<TrustManager>(trustAllManager), SecureRandom())
            builder
                .sslSocketFactory(sslContext.socketFactory, trustAllManager)
                .hostnameVerifier { _, _ -> true }
        }.getOrDefault(builder)
    }
}
