package com.nexora.x.qa

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class QaRequestResult(
    val url: String,
    val finalUrl: String,
    val statusCode: Int,
    val latencyMs: Long,
    val redirectCount: Int,
    val contentType: String,
    val contentLength: Long,
    val cookiesReceived: List<String>,
    val headersSummary: String,
    val success: Boolean,
    val error: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Genuine Website Request & QA Testing engine with an optional built-in loopback test server
 * bound strictly to 127.0.0.1 for safe authorized local QA testing (zero fake hits).
 */
object WebsiteQaTester {

    private val running = AtomicBoolean(false)
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    var localServerPort: Int = 0
        private set

    fun isLocalServerRunning(): Boolean = running.get()

    fun startLocalTestServer(): String {
        if (running.get() && localServerPort > 0) {
            return "http://127.0.0.1:$localServerPort/"
        }
        return runCatching {
            val socket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            localServerPort = socket.localPort
            running.set(true)

            Thread({
                while (running.get()) {
                    val client: Socket = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    handleClient(client)
                }
            }, "NexoraLocalQaServer").apply {
                isDaemon = true
                start()
            }
            "http://127.0.0.1:$localServerPort/"
        }.getOrElse {
            running.set(false)
            "Error: ${it.message}"
        }
    }

    fun stopLocalTestServer() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        localServerPort = 0
    }

    private fun handleClient(socket: Socket) {
        runCatching {
            socket.use { s ->
                s.soTimeout = 3000
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val reqLine = reader.readLine().orEmpty()
                val path = reqLine.split(" ").getOrNull(1) ?: "/"
                val headers = mutableListOf<String>()
                var line = reader.readLine()
                while (!line.isNullOrEmpty()) {
                    headers.add(line)
                    line = reader.readLine()
                }
                val out = s.getOutputStream()
                if (path == "/redirect") {
                    val resp = "HTTP/1.1 302 Found\r\nLocation: /ok\r\nConnection: close\r\n\r\n"
                    out.write(resp.toByteArray(Charsets.UTF_8))
                } else {
                    val ua = headers.firstOrNull { it.startsWith("User-Agent:", true) } ?: "User-Agent: unknown"
                    val cookieIn = headers.firstOrNull { it.startsWith("Cookie:", true) } ?: "Cookie: (none)"
                    val body = """
                        <!doctype html><html><head><meta charset="utf-8"><title>Nexora X Local QA Server</title>
                        <style>body{background:#000;color:#eafff2;font-family:system-ui;padding:18px}code{color:#00ff66}button,input{padding:8px 12px;border-radius:8px;border:1px solid #00ff66;background:#0a1911;color:#eafff2;margin:4px 0}.spacer{height:900px;border-left:2px dashed #1c3a29;padding-left:12px;margin-top:20px}</style></head>
                        <body><h2>Nexora X Local Loopback QA Server</h2>
                        <p>Path: <code>$path</code></p>
                        <p>$ua</p><p>$cookieIn</p>
                        <p id="js">JS check: pending</p>
                        <button id="qa-btn" onclick="document.getElementById('btn-out').textContent='Button clicked @ '+Date.now()">QA Test Button</button>
                        <p id="btn-out">Button state: idle</p>
                        <form id="qa-form" onsubmit="event.preventDefault();document.getElementById('form-out').textContent='Form submitted: '+document.getElementById('qa-input').value">
                        <input id="qa-input" placeholder="Test input" value="nexora-ok" />
                        <button type="submit">Submit QA Form</button></form>
                        <p id="form-out">Form state: idle</p>
                        <a href="/ok" id="internal-link" style="color:#00ff66">Internal QA Link (/ok)</a>
                        <div class="spacer">Scrollable QA region for Scroll Up / Scroll Down testing.</div>
                        <p>Bottom marker reached.</p>
                        <script>document.getElementById('js').textContent='JS check: executed ('+window.innerWidth+'x'+window.innerHeight+' @ '+window.devicePixelRatio+'x)';</script>
                        </body></html>
                    """.trimIndent()
                    val bodyBytes = body.toByteArray(Charsets.UTF_8)
                    val header = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/html; charset=utf-8\r\n" +
                        "Set-Cookie: nexora_qa_session=active; Path=/; SameSite=Lax\r\n" +
                        "X-Nexora-QA: local-loopback\r\n" +
                        "Content-Length: ${bodyBytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(header.toByteArray(Charsets.UTF_8))
                    out.write(bodyBytes)
                }
                out.flush()
            }
        }
    }

    suspend fun runHttpCheck(rawUrl: String, userAgent: String? = null): QaRequestResult =
        withContext(Dispatchers.IO) {
            val redirects = mutableListOf<String>()
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .followRedirects(true)
                .addNetworkInterceptor { chain ->
                    val resp = chain.proceed(chain.request())
                    if (resp.isRedirect) {
                        redirects.add("${resp.code} -> ${resp.header("Location").orEmpty()}")
                    }
                    resp
                }
                .build()

            val start = System.currentTimeMillis()
            try {
                val reqBuilder = Request.Builder().url(rawUrl)
                if (!userAgent.isNullOrBlank()) reqBuilder.header("User-Agent", userAgent)
                else reqBuilder.header("User-Agent", "NexoraX/1.1.0 QA")

                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val bytes = resp.body?.bytes()?.size?.toLong() ?: 0L
                    val cookies = resp.headers("Set-Cookie")
                    val hdrs = buildString {
                        resp.headers.names().take(10).forEach { name ->
                            appendLine("$name: ${resp.header(name)}")
                        }
                    }.trim()
                    QaRequestResult(
                        url = rawUrl,
                        finalUrl = resp.request.url.toString(),
                        statusCode = resp.code,
                        latencyMs = latency,
                        redirectCount = redirects.size,
                        contentType = resp.header("Content-Type").orEmpty().ifBlank { "unknown" },
                        contentLength = bytes,
                        cookiesReceived = cookies,
                        headersSummary = hdrs,
                        success = resp.isSuccessful
                    )
                }
            } catch (e: Exception) {
                QaRequestResult(
                    url = rawUrl,
                    finalUrl = rawUrl,
                    statusCode = 0,
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(0L),
                    redirectCount = redirects.size,
                    contentType = "—",
                    contentLength = 0L,
                    cookiesReceived = emptyList(),
                    headersSummary = "",
                    success = false,
                    error = (e.message ?: e::class.java.simpleName).take(180)
                )
            }
        }
}
