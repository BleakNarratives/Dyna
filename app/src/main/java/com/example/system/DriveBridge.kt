package com.example.system

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveFileItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String,
    val sizeBytes: Long
)

data class DriveOpResult<T>(
    val ok: Boolean,
    val data: T? = null,
    val detail: String
)

/**
 * Real Google Drive OAuth 2.0 & REST v3 client (`drive.readonly` & `drive.file`).
 * Uses Jetpack / Play Services `Identity.getAuthorizationClient` for interactive token
 * consent and `OkHttpClient` for file listing, pulling, and uploading.
 */
class DriveBridge(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        val DRIVE_SCOPES = listOf(
            Scope("https://www.googleapis.com/auth/drive.readonly"),
            Scope("https://www.googleapis.com/auth/drive.file")
        )
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"

        fun buildListUrl(query: String): String {
            val cleanQuery = query.trim()
            val qClause = if (cleanQuery.isBlank()) {
                "trashed = false"
            } else {
                val safe = cleanQuery.replace("'", "\\'")
                "trashed = false and name contains '$safe'"
            }
            val encodedQ = URLEncoder.encode(qClause, "UTF-8")
            val fields = URLEncoder.encode("files(id,name,mimeType,modifiedTime,size)", "UTF-8")
            return "$DRIVE_FILES_URL?pageSize=20&orderBy=modifiedTime%20desc&fields=$fields&q=$encodedQ"
        }

        fun parseFilesJson(jsonBody: String): List<DriveFileItem> {
            val root = JSONObject(jsonBody)
            val arr = root.optJSONArray("files") ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DriveFileItem(
                            id = obj.optString("id"),
                            name = obj.optString("name", "untitled"),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            modifiedTime = obj.optString("modifiedTime", ""),
                            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L
                        )
                    )
                }
            }
        }
    }

    fun requestAuthorization(
        context: Context,
        onAccessToken: (String) -> Unit,
        onResolutionNeeded: (IntentSenderRequest) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(DRIVE_SCOPES)
                .build()
            Identity.getAuthorizationClient(context)
                .authorize(authRequest)
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val sender = result.pendingIntent?.intentSender
                        if (sender != null) {
                            onResolutionNeeded(IntentSenderRequest.Builder(sender).build())
                        } else {
                            onError("Google Drive authorization required but IntentSender was null.")
                        }
                    } else {
                        val token = result.accessToken
                        if (!token.isNullOrBlank()) {
                            onAccessToken(token)
                        } else {
                            onError("Authorization completed without an access token.")
                        }
                    }
                }
                .addOnFailureListener { exc ->
                    onError(exc.localizedMessage ?: "Play Services Google Drive authorization unavailable on this device.")
                }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "AuthorizationClient unavailable.")
        }
    }

    fun extractTokenFromIntent(context: Context, intentData: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intentData)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("Google Drive token missing in activity result"))
            }
        } catch (e: Exception) {
            Log.w("DriveBridge", "Auth resolution failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun listFiles(accessToken: String, query: String = ""): DriveOpResult<List<DriveFileItem>> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) {
                return@withContext DriveOpResult(false, detail = "Authorize Google Drive or provide an OAuth token first.")
            }
            try {
                val req = Request.Builder()
                    .url(buildListUrl(query))
                    .header("Authorization", "Bearer ${accessToken.trim()}")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext DriveOpResult(false, detail = "Drive HTTP ${resp.code}: ${body.take(140)}")
                    }
                    val parsed = parseFilesJson(body)
                    DriveOpResult(true, parsed, "Loaded ${parsed.size} file(s) from Google Drive")
                }
            } catch (e: Exception) {
                DriveOpResult(false, detail = "Drive list error: ${e.localizedMessage}")
            }
        }

    suspend fun downloadFileText(accessToken: String, file: DriveFileItem): DriveOpResult<String> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) {
                return@withContext DriveOpResult(false, detail = "Missing Drive OAuth token")
            }
            val url = if (file.mimeType == "application/vnd.google-apps.document") {
                "$DRIVE_FILES_URL/${file.id}/export?mimeType=text/plain"
            } else {
                "$DRIVE_FILES_URL/${file.id}?alt=media"
            }
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${accessToken.trim()}")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext DriveOpResult(false, detail = "Drive pull HTTP ${resp.code}")
                    }
                    DriveOpResult(true, text, "Pulled ${file.name} (${text.length} chars)")
                }
            } catch (e: Exception) {
                DriveOpResult(false, detail = "Drive pull failed: ${e.localizedMessage}")
            }
        }

    suspend fun uploadDocText(
        accessToken: String,
        fileName: String,
        content: String
    ): DriveOpResult<String> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext DriveOpResult(false, detail = "Missing Drive OAuth token")
        }
        try {
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", "text/plain")
            }.toString()

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(content.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                .build()

            val req = Request.Builder()
                .url(DRIVE_UPLOAD_URL)
                .header("Authorization", "Bearer ${accessToken.trim()}")
                .post(multipart)
                .build()

            http.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext DriveOpResult(false, detail = "Drive push HTTP ${resp.code}: ${respBody.take(120)}")
                }
                val createdId = runCatching { JSONObject(respBody).optString("id") }.getOrDefault("")
                DriveOpResult(true, createdId, "Uploaded $fileName to Google Drive (id: ${createdId.take(12)})")
            }
        } catch (e: Exception) {
            DriveOpResult(false, detail = "Drive push error: ${e.localizedMessage}")
        }
    }
}
