package com.iptv.player.data

import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * İsteğe bağlı (varsayılan KAPALI): süresi dolmuş / kendi imzalı sertifikalı https sağlayıcıları için
 * sertifika doğrulamasını gevşetir. Güvenliği zayıflatır; yalnızca kullanıcı Ayarlar'dan açarsa devreye girer.
 */
object TlsTrust {
    private val originalFactory: SSLSocketFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
    private val originalVerifier: HostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()

    private val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    fun apply(allowInvalid: Boolean) {
        if (allowInvalid) {
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
            HttpsURLConnection.setDefaultSSLSocketFactory(ctx.socketFactory)
            HttpsURLConnection.setDefaultHostnameVerifier { _, _ -> true }
        } else {
            HttpsURLConnection.setDefaultSSLSocketFactory(originalFactory)
            HttpsURLConnection.setDefaultHostnameVerifier(originalVerifier)
        }
    }
}
