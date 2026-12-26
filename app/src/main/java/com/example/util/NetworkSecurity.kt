package com.example.util

import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * Shared network and filesystem confinement helpers for KiddoFlix.
 */
object NetworkSecurity {

    private val BLOCKED_HOST_SUFFIXES = listOf(".localhost", ".local", ".internal", ".home.arpa")

    /**
     * Validates that [rawUrl] is a public HTTPS URL without embedded credentials,
     * localhost names, or private/loopback/link-local/reserved IP targets.
     *
     * Set [resolveDns] to `true` only on background threads (e.g. Dispatchers.IO / Worker).
     */
    fun isSafePublicHttpsUrl(rawUrl: String, resolveDns: Boolean = false): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.userInfo.isNullOrEmpty()) return false

        val host = uri.host?.trim()?.lowercase()?.trimEnd('.') ?: return false
        if (host.isEmpty()) return false
        if (host == "localhost" || BLOCKED_HOST_SUFFIXES.any { host.endsWith(it) }) {
            return false
        }

        val unwrappedHost = host.removePrefix("[").removeSuffix("]")
        val isIpLiteral = isIpv4Literal(unwrappedHost) || unwrappedHost.contains(':')

        if (isIpLiteral) {
            val addr = runCatching { InetAddress.getByName(unwrappedHost) }.getOrNull() ?: return false
            return isPublicAddress(addr)
        }

        if (resolveDns) {
            val addresses = runCatching { InetAddress.getAllByName(unwrappedHost) }.getOrNull()
                ?: return false
            if (addresses.isEmpty() || addresses.any { !isPublicAddress(it) }) {
                return false
            }
        }
        return true
    }

    /**
     * Verifies that [candidate] resolves inside at least one of [allowedDirs]
     * after canonicalizing symlinks and `..` segments.
     */
    fun isPathWithin(candidate: File, vararg allowedDirs: File): Boolean {
        val targetPath = runCatching { candidate.canonicalPath }.getOrNull() ?: return false
        return allowedDirs.any { dir ->
            val basePath = runCatching { dir.canonicalPath }.getOrNull() ?: return@any false
            val prefix = if (basePath.endsWith(File.separator)) basePath else "$basePath${File.separator}"
            targetPath == basePath || targetPath.startsWith(prefix)
        }
    }

    private fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }

        return when (address) {
            is Inet4Address -> {
                val b = address.address.map { it.toInt() and 0xFF }
                val first = b[0]
                val second = b[1]
                when {
                    first == 0 -> false // 0.0.0.0/8 "this network"
                    first == 10 -> false // 10.0.0.0/8 RFC 1918
                    first == 100 && second in 64..127 -> false // 100.64.0.0/10 CGNAT
                    first == 127 -> false // 127.0.0.0/8 loopback
                    first == 169 && second == 254 -> false // 169.254.0.0/16 link-local / cloud metadata
                    first == 172 && second in 16..31 -> false // 172.16.0.0/12 RFC 1918
                    first == 192 && second == 0 && b[2] == 0 -> false // 192.0.0.0/24 IETF protocol assignments
                    first == 192 && second == 168 -> false // 192.168.0.0/16 RFC 1918
                    first == 198 && second in 18..19 -> false // 198.18.0.0/15 benchmarking
                    first >= 224 -> false // multicast & reserved
                    else -> true
                }
            }
            is Inet6Address -> {
                val first = address.address[0].toInt() and 0xFF
                // Block fc00::/7 (Unique Local Addresses)
                if ((first and 0xFE) == 0xFC) return false
                // Block IPv4-mapped IPv6 addresses (::ffff:a.b.c.d) pointing to private IPv4
                if (address.isIPv4CompatibleAddress) return false
                val bytes = address.address
                val isV4Mapped = (0 until 10).all { bytes[it].toInt() == 0 } &&
                    (bytes[10].toInt() and 0xFF) == 0xFF &&
                    (bytes[11].toInt() and 0xFF) == 0xFF
                if (isV4Mapped) {
                    val v4 = InetAddress.getByAddress(bytes.copyOfRange(12, 16))
                    return isPublicAddress(v4)
                }
                true
            }
            else -> false
        }
    }

    private fun isIpv4Literal(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val num = part.toIntOrNull()
            num != null && num in 0..255
        }
    }
}
