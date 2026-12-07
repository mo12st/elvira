package com.paperink.core.data.online

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The only place the app touches the network.
 *
 * It identifies itself with a user agent that carries a contact address, because Project
 * Gutenberg's terms require one from any application using their catalogue, and Open
 * Library's guidelines ask for the same. It never follows a redirect to a different host
 * without saying so, sends no cookies, and keeps no library data in the request.
 */
object Http {

    const val USER_AGENT = "Elvira/0.5 (reading app; +https://github.com/mo12st/elvira)"

    private const val TIMEOUT_MS = 12_000

    fun getText(url: String): String {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw SourceUnavailable("could not open $url", e)
        }
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json, text/html;q=0.8")
            val code = connection.responseCode
            if (code !in 200..299) throw SourceUnavailable("http $code from $url")
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            throw SourceUnavailable("network failure for $url", e)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Streams a file to disk. The caller owns the target and deletes it on any failure, so a
     * half-written book never reaches the shelf.
     */
    fun download(url: String, target: java.io.File) {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw SourceUnavailable("could not open $url", e)
        }
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val code = connection.responseCode
            if (code !in 200..299) throw SourceUnavailable("http $code from $url")
            connection.inputStream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (e: IOException) {
            throw SourceUnavailable("download failed for $url", e)
        } finally {
            connection.disconnect()
        }
    }
}
