package com.nexora.x.network

import com.google.gson.JsonParser
import com.nexora.x.core.ProxyProtocol
import com.nexora.x.database.ProxyEntity
import com.nexora.x.security.KeystoreCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit

data class ProxyCheckResult(
    val live: Boolean,
    val externalIp: String = "",
    val countryCode: String = "",
    val countryName: String = "",
    val city: String = "",
    val isp: String = "",
    val latencyMs: Long = -1L,
    val error: String = "",
    val directFallbackUsed: Boolean = false
)

/**
 * Tests proxies using OkHttp strictly through the configured endpoint.
 * Explicitly prevents direct fallback via a locked ProxySelector.
 */
object ProxyTester {

    suspend fun testProxy(proxy: ProxyEntity, timeoutSeconds: Long = 10L): ProxyCheckResult =
        withContext(Dispatchers.IO) {
            val password = KeystoreCrypto.decrypt(proxy.encryptedPassword)
            val protocol = ProxyProtocol.fromString(proxy.protocol)

            val javaProxyType = when (protocol) {
                ProxyProtocol.SOCKS5 -> Proxy.Type.SOCKS
                ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> Proxy.Type.HTTP
            }
            val javaProxy = Proxy(javaProxyType, InetSocketAddress.createUnresolved(proxy.host, proxy.port))

            val lockedSelector = object : ProxySelector() {
                override fun select(uri: URI?): MutableList<Proxy> = mutableListOf(javaProxy)
                override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
                    // Fail closed: do NOT fall back to Proxy.NO_PROXY
                }
            }

            val builder = OkHttpClient.Builder()
                .proxySelector(lockedSelector)
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)

            if (proxy.username.isNotBlank() && protocol != ProxyProtocol.SOCKS5) {
                val credential = Credentials.basic(proxy.username, password)
                builder.proxyAuthenticator(Authenticator { _, response ->
                    if (response.request.header("Proxy-Authorization") != null) return@Authenticator null
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credential)
                        .build()
                })
            }

            val usingSocksAuth = proxy.username.isNotBlank() && protocol == ProxyProtocol.SOCKS5
            if (usingSocksAuth) {
                // Scope authenticator narrowly during the test call
                java.net.Authenticator.setDefault(object : java.net.Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication? {
                        return if (requestorType == RequestorType.PROXY &&
                            requestingHost.equals(proxy.host, ignoreCase = true)
                        ) {
                            PasswordAuthentication(proxy.username, password.toCharArray())
                        } else null
                    }
                })
            }

            val client = builder.build()
            val start = System.currentTimeMillis()

            try {
                val firstAttempt = queryGeoEndpoint(client, "https://ipwho.is/", isIpWho = true)
                    ?: queryGeoEndpoint(client, "https://ipinfo.io/json", isIpWho = false)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)

                if (firstAttempt != null && firstAttempt.externalIp.isNotBlank()) {
                    firstAttempt.copy(live = true, latencyMs = latency, directFallbackUsed = false)
                } else {
                    ProxyCheckResult(
                        live = false,
                        latencyMs = latency,
                        error = "Connected but IP response could not be parsed (no direct fallback used)"
                    )
                }
            } catch (e: Exception) {
                ProxyCheckResult(
                    live = false,
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(0L),
                    error = (e.message ?: e::class.java.simpleName).take(160),
                    directFallbackUsed = false
                )
            } finally {
                if (usingSocksAuth) {
                    java.net.Authenticator.setDefault(null)
                }
            }
        }

    /**
     * Tests the device's own direct connection (used only for Diagnostics / Local Mode check).
     */
    suspend fun checkDirectIp(timeoutSeconds: Long = 8L): ProxyCheckResult =
        withContext(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build()
            val start = System.currentTimeMillis()
            try {
                val res = queryGeoEndpoint(client, "https://ipwho.is/", isIpWho = true)
                    ?: queryGeoEndpoint(client, "https://ipinfo.io/json", isIpWho = false)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                res?.copy(live = true, latencyMs = latency)
                    ?: ProxyCheckResult(live = false, latencyMs = latency, error = "Empty IP response")
            } catch (e: Exception) {
                ProxyCheckResult(
                    live = false,
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(0L),
                    error = (e.message ?: "Network unreachable").take(160)
                )
            }
        }

    private fun queryGeoEndpoint(client: OkHttpClient, url: String, isIpWho: Boolean): ProxyCheckResult? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "NexoraX/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null
            val obj = JsonParser.parseString(body).asJsonObject
            return if (isIpWho) {
                val ok = !obj.has("success") || obj.get("success").asBoolean
                if (!ok) return null
                ProxyCheckResult(
                    live = true,
                    externalIp = obj.get("ip")?.asString.orEmpty(),
                    countryCode = obj.get("country_code")?.asString.orEmpty(),
                    countryName = obj.get("country")?.asString.orEmpty(),
                    city = obj.get("city")?.asString.orEmpty(),
                    isp = obj.getAsJsonObject("connection")?.get("isp")?.asString.orEmpty()
                )
            } else {
                ProxyCheckResult(
                    live = true,
                    externalIp = obj.get("ip")?.asString.orEmpty(),
                    countryCode = obj.get("country")?.asString.orEmpty(),
                    countryName = obj.get("country")?.asString.orEmpty(),
                    city = obj.get("city")?.asString.orEmpty(),
                    isp = obj.get("org")?.asString.orEmpty()
                )
            }
        }
    }
}
