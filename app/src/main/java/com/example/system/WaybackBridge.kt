package com.example.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WaybackSnapshotResult(
    val ok: Boolean,
    val targetUrl: String,
    val archivedUrl: String? = null,
    val timestamp: String? = null,
    val detail: String
)

/**
 * Real Internet Archive / Wayback Machine HTTP bridge (`archive.org`).
 * Queries live Wayback snapshot availability and triggers Save-Page-Now captures.
 */
class WaybackBridge(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        fun buildAvailabilityUrl(targetUrl: String): String {
            val encoded = URLEncoder.encode(targetUrl.trim(), "UTF-8")
            return "https://archive.org/wayback/available?url=$encoded"
        }

        fun buildSaveUrl(targetUrl: String): String {
            val clean = targetUrl.trim().let {
                if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
            }
            return "https://web.archive.org/save/$clean"
        }

        fun parseAvailabilityJson(targetUrl: String, jsonBody: String): WaybackSnapshotResult {
            val root = JSONObject(jsonBody)
            val snapshots = root.optJSONObject("archived_snapshots")
            val closest = snapshots?.optJSONObject("closest")
            return if (closest != null && closest.optBoolean("available", false)) {
                val url = closest.optString("url")
                val ts = closest.optString("timestamp")
                WaybackSnapshotResult(
                    ok = true,
                    targetUrl = targetUrl,
                    archivedUrl = url,
                    timestamp = ts,
                    detail = "Wayback snapshot available ($ts)"
                )
            } else {
                WaybackSnapshotResult(
                    ok = false,
                    targetUrl = targetUrl,
                    detail = "No archived Wayback snapshot found yet for $targetUrl"
                )
            }
        }
    }

    suspend fun checkAvailability(targetUrl: String): WaybackSnapshotResult = withContext(Dispatchers.IO) {
        val clean = targetUrl.trim()
        if (clean.isBlank()) {
            return@withContext WaybackSnapshotResult(false, "", detail = "Enter a URL to inspect in Wayback Machine.")
        }
        try {
            val req = Request.Builder()
                .url(buildAvailabilityUrl(clean))
                .header("User-Agent", "MEBOARD-Aether-ArchiveBridge/1.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext WaybackSnapshotResult(false, clean, detail = "Wayback HTTP ${resp.code}")
                }
                parseAvailabilityJson(clean, body)
            }
        } catch (e: Exception) {
            WaybackSnapshotResult(false, clean, detail = "Wayback lookup failed: ${e.localizedMessage}")
        }
    }

    suspend fun triggerSavePageNow(targetUrl: String): WaybackSnapshotResult = withContext(Dispatchers.IO) {
        val clean = targetUrl.trim()
        if (clean.isBlank()) {
            return@withContext WaybackSnapshotResult(false, "", detail = "Enter a URL to archive to Wayback Machine.")
        }
        try {
            val saveUrl = buildSaveUrl(clean)
            val req = Request.Builder()
                .url(saveUrl)
                .header("User-Agent", "MEBOARD-Aether-ArchiveBridge/1.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val location = resp.header("Content-Location") ?: resp.header("Location")
                val resolved = when {
                    !location.isNullOrBlank() && location.startsWith("/") -> "https://web.archive.org$location"
                    !location.isNullOrBlank() -> location
                    else -> saveUrl
                }
                if (resp.isSuccessful || resp.code in 300..399) {
                    WaybackSnapshotResult(
                        ok = true,
                        targetUrl = clean,
                        archivedUrl = resolved,
                        detail = "Archived via Wayback (HTTP ${resp.code})"
                    )
                } else {
                    WaybackSnapshotResult(false, clean, detail = "Wayback save HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            WaybackSnapshotResult(false, clean, detail = "Wayback archive failed: ${e.localizedMessage}")
        }
    }
}
