package org.trailedger.core.maps

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile

/**
 * HTTP tile reader for user-configured raster providers. It sends a stable
 * User-Agent, honours ETag revalidation and resumes partial files with Range.
 * MapLibre's own offline regions use the same policy through our provider config.
 */
class TileFetcher(userAgent: String) {
    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", userAgent)
                    .build()
            )
        }
        .build()

    data class Result(val status: Status, val etag: String?)
    enum class Status { DOWNLOADED, UNCHANGED, FAILED }

    fun fetch(url: String, destination: File, previousEtag: String? = null): Result {
        val builder = Request.Builder().url(url)
        previousEtag?.let { builder.header("If-None-Match", it) }
        if (destination.exists() && destination.length() > 0L) {
            builder.header("Range", "bytes=${destination.length()}-")
        }
        return try {
            client.newCall(builder.build()).execute().use { response ->
                val etag = response.header("ETag")
                when (response.code) {
                    304 -> Result(Status.UNCHANGED, etag ?: previousEtag)
                    200, 206 -> {
                        destination.parentFile?.mkdirs()
                        val append = response.code == 206
                        RandomAccessFile(destination, if (append) "rw" else "rw").use { file ->
                            if (!append) file.setLength(0L)
                            file.seek(file.length())
                            response.body?.byteStream()?.use { input ->
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    file.write(buffer, 0, read)
                                }
                            }
                        }
                        Result(Status.DOWNLOADED, etag)
                    }
                    else -> Result(Status.FAILED, etag)
                }
            }
        } catch (_: Exception) {
            Result(Status.FAILED, previousEtag)
        }
    }
}
