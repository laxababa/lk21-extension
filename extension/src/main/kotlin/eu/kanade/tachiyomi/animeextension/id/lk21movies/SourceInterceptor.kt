package eu.kanade.tachiyomi.animeextension.id.lk21movies

import lk21.core.Urls
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** Marks HTML page requests. Posters share the client and may come from a CDN. */
object PageTag

/**
 * Network interceptor, so it also sees every redirect hop. Tagged page requests may only reach
 * source mirrors, are spaced at least one second apart, and 429 is reported, not retried.
 */
class SourceInterceptor : Interceptor {
    private var last = 0L

    override fun intercept(chain: Interceptor.Chain): Response {
        if (chain.request().tag(PageTag::class.java) == null) return chain.proceed(chain.request())
        val host = chain.request().url.host
        if (!Urls.isSourceHost(host)) throw IOException("Pengalihan ke situs luar ditolak: $host")
        synchronized(this) {
            val wait = last + 1000 - System.currentTimeMillis()
            if (wait > 0) Thread.sleep(wait)
            last = System.currentTimeMillis()
        }
        if (chain.call().isCanceled()) throw IOException("Dibatalkan")
        val response = chain.proceed(chain.request())
        if (response.code == 429) {
            val after = response.header("Retry-After")?.toLongOrNull()
            response.close()
            throw IOException("Situs membatasi permintaan (429)." + (after?.let { " Coba lagi dalam $it detik." } ?: ""))
        }
        return response
    }
}
