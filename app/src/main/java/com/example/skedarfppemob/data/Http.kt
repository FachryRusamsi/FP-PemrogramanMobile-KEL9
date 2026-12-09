package com.example.skedarfppemob.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Klien HTTP kecil berbasis HttpURLConnection — cukup untuk REST/JSON tanpa tambahan library. */
object Http {
    const val USER_AGENT = "SKEDAR-Android/1.0 (FP Pemrograman Mobile; student project)"

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        request("GET", url, headers, null, null, 30_000)

    suspend fun postJson(url: String, body: String, headers: Map<String, String> = emptyMap()): String =
        request("POST", url, headers, body, "application/json", 30_000)

    suspend fun postForm(url: String, form: Map<String, String>, readTimeoutMs: Int = 30_000): String {
        val body = form.entries.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        return request("POST", url, emptyMap(), body, "application/x-www-form-urlencoded", readTimeoutMs)
    }

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private suspend fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        contentType: String?,
        readTimeoutMs: Int,
    ): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = readTimeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType ?: "application/json")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("HTTP $code dari ${URL(url).host}: ${text.take(200)}")
            text
        } finally {
            conn.disconnect()
        }
    }
}
