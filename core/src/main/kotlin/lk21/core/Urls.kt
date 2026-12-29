package lk21.core

import java.net.URI

object Urls {
    const val DEFAULT_BASE = "https://tv14.lk21official.cc"

    private val MIRROR = Regex("""tv\d{1,3}\.lk21official\.cc""")
    private val DETAIL = Regex("""/[a-z0-9]+(?:-[a-z0-9]+)*-(?:19|20)\d{2}(?:-\d{1,2})?""")

    fun isSourceHost(host: String?): Boolean = host != null && MIRROR.matches(host.lowercase())

    /** Returns a safe base URL, or the default when the input is not an https source mirror. */
    fun sanitizeBase(input: String?): String {
        val uri = parse(input?.trim()) ?: return DEFAULT_BASE
        val ok = uri.scheme == "https" && isSourceHost(uri.host) && uri.userInfo == null && uri.port == -1
        return if (ok) "https://${uri.host.lowercase()}" else DEFAULT_BASE
    }

    private fun parse(value: String?): URI? =
        if (value.isNullOrBlank()) null else runCatching { URI(value.replace(" ", "%20")) }.getOrNull()

    private fun resolve(base: String, href: String?): URI? {
        val ref = parse(href?.trim()) ?: return null
        return runCatching { URI("$base/").resolve(ref) }.getOrNull()
    }

    /** Path of a same-source link without trailing slash, query links rejected. */
    fun sourcePath(base: String, href: String?): String? {
        val uri = resolve(base, href) ?: return null
        if (uri.scheme != "https" && uri.scheme != "http") return null
        if (!isSourceHost(uri.host) || uri.userInfo != null || uri.rawQuery != null) return null
        return uri.rawPath?.trimEnd('/')?.takeIf { it.isNotEmpty() }
    }

    fun detailPath(base: String, href: String?): String? =
        sourcePath(base, href)?.takeIf { DETAIL.matches(it) }

    /** Posters may live on a CDN, so any host is allowed, but only over http(s). */
    fun imageUrl(base: String, src: String?): String? {
        val uri = resolve(base, src) ?: return null
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host == null || uri.userInfo != null) return null
        return uri.toString()
    }
}
