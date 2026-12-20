package com.nexora.x.core

/**
 * Parses common proxy formats:
 * - host:port
 * - host:port:user:pass
 * - http://host:port
 * - https://user:pass@host:port
 * - socks5://user:pass@host:port
 */
object ProxyParser {

    fun parseLine(raw: String, defaultProtocol: ProxyProtocol = ProxyProtocol.HTTP): ParsedProxy? {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return null

        var protocol = defaultProtocol
        var body = line

        val schemeIdx = line.indexOf("://")
        if (schemeIdx > 0) {
            val scheme = line.substring(0, schemeIdx).lowercase()
            protocol = when (scheme) {
                "http" -> ProxyProtocol.HTTP
                "https" -> ProxyProtocol.HTTPS
                "socks5", "socks5h", "socks" -> ProxyProtocol.SOCKS5
                else -> return null
            }
            body = line.substring(schemeIdx + 3)
        }

        // Remove trailing path if any
        val slashIdx = body.indexOf('/')
        if (slashIdx >= 0) body = body.substring(0, slashIdx)

        var user: String? = null
        var pass: String? = null
        var hostPort = body

        val atIdx = body.lastIndexOf('@')
        if (atIdx >= 0) {
            val authPart = body.substring(0, atIdx)
            hostPort = body.substring(atIdx + 1)
            val colonIdx = authPart.indexOf(':')
            if (colonIdx >= 0) {
                user = authPart.substring(0, colonIdx)
                pass = authPart.substring(colonIdx + 1)
            } else {
                user = authPart
            }
        }

        val parts = hostPort.split(':')
        return when {
            parts.size == 2 -> {
                val host = parts[0].trim()
                val port = parts[1].trim().toIntOrNull() ?: return null
                if (!isValidHost(host) || port !in 1..65535) return null
                ParsedProxy(protocol, host, port, user, pass)
            }
            parts.size == 4 && user == null -> {
                val host = parts[0].trim()
                val port = parts[1].trim().toIntOrNull() ?: return null
                if (!isValidHost(host) || port !in 1..65535) return null
                ParsedProxy(protocol, host, port, parts[2], parts[3])
            }
            else -> null
        }
    }

    fun parseBulk(text: String, defaultProtocol: ProxyProtocol = ProxyProtocol.HTTP): List<ParsedProxy> =
        text.lineSequence()
            .mapNotNull { parseLine(it, defaultProtocol) }
            .distinctBy { "${it.protocol}:${it.host}:${it.port}:${it.username.orEmpty()}" }
            .toList()

    private fun isValidHost(host: String): Boolean {
        if (host.isBlank() || host.length > 253 || host.contains(' ')) return false
        return host.matches(Regex("^[A-Za-z0-9._-]+$"))
    }
}
