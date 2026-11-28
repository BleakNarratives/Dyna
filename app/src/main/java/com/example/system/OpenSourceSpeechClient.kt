package com.example.system

import com.example.core.settings.OpenSourceSpeechConfig
import com.example.core.settings.VoicePersona
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SpeechEndpointProbeResult(
    val endpointLabel: String,
    val url: String,
    val reachable: Boolean,
    val statusCode: Int?,
    val latencyMs: Long,
    val detail: String
)

data class OpenSourceTtsResult(
    val succeeded: Boolean,
    val audioBytes: ByteArray = ByteArray(0),
    val detail: String
)

/**
 * HTTP client connecting MEBOARD Aether / Aethra to user-hosted open-source voice inference
 * servers (Faster-Whisper / Whisper.cpp STT, Coqui XTTS-v2 / Kokoro / Piper TTS + Voice Cloning,
 * and Moshi / Qwen2-Audio S2S).
 *
 * Strictly reports real network/HTTP status codes — never fabricates simulated connectivity.
 */
class OpenSourceSpeechClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    suspend fun probeEndpoints(config: OpenSourceSpeechConfig): List<SpeechEndpointProbeResult> =
        withContext(Dispatchers.IO) {
            val targets = listOf(
                "STT (Whisper)" to config.sttEndpointUrl,
                "TTS / Voice Clone" to config.ttsEndpointUrl,
                "Speech-to-Speech" to config.s2sEndpointUrl
            )
            targets.map { (label, rawUrl) ->
                probeSingle(label, rawUrl, config.bearerToken)
            }
        }

    fun probeSingle(label: String, rawUrl: String, bearerToken: String): SpeechEndpointProbeResult {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return SpeechEndpointProbeResult(
                endpointLabel = label,
                url = "",
                reachable = false,
                statusCode = null,
                latencyMs = 0L,
                detail = "NOT_CONFIGURED (device native fallback active)"
            )
        }
        val httpUrl = when {
            url.startsWith("ws://") -> "http://" + url.removePrefix("ws://")
            url.startsWith("wss://") -> "https://" + url.removePrefix("wss://")
            url.startsWith("http://") || url.startsWith("https://") -> url
            else -> return SpeechEndpointProbeResult(
                endpointLabel = label,
                url = url,
                reachable = false,
                statusCode = null,
                latencyMs = 0L,
                detail = "Invalid scheme — expected http(s):// or ws(s)://"
            )
        }

        val start = System.currentTimeMillis()
        return try {
            val reqBuilder = Request.Builder().url(httpUrl).get()
            if (bearerToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $bearerToken")
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val ok = resp.code in 200..499 // 405 Method Not Allowed on GET /v1/... still proves live server socket
                SpeechEndpointProbeResult(
                    endpointLabel = label,
                    url = url,
                    reachable = ok,
                    statusCode = resp.code,
                    latencyMs = elapsed,
                    detail = "HTTP ${resp.code} (${elapsed}ms)"
                )
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            SpeechEndpointProbeResult(
                endpointLabel = label,
                url = url,
                reachable = false,
                statusCode = null,
                latencyMs = elapsed,
                detail = e.localizedMessage ?: "Connection refused"
            )
        }
    }

    /**
     * Posts a real OpenAI/XTTS/Kokoro compatible JSON TTS synthesis request to [OpenSourceSpeechConfig.ttsEndpointUrl].
     * Builds deterministic payload metadata even when server is offline so callers can fall back to device TTS.
     */
    suspend fun requestTtsAudio(
        config: OpenSourceSpeechConfig,
        text: String,
        persona: VoicePersona
    ): OpenSourceTtsResult = withContext(Dispatchers.IO) {
        val url = config.ttsEndpointUrl.trim()
        if (url.isBlank()) {
            return@withContext OpenSourceTtsResult(false, detail = "TTS endpoint empty — using native ${persona.displayName} TTS")
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext OpenSourceTtsResult(false, detail = "Invalid TTS URL scheme")
        }

        try {
            val payload = buildTtsJsonPayload(text, persona, config.voiceCloneRefLabel)
            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val reqBuilder = Request.Builder().url(url).post(body)
            if (config.bearerToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${config.bearerToken}")
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    val bytes = resp.body?.bytes() ?: ByteArray(0)
                    OpenSourceTtsResult(true, bytes, "Synthesized ${bytes.size} bytes from open-source TTS")
                } else {
                    OpenSourceTtsResult(false, detail = "TTS HTTP ${resp.code}: ${resp.message}")
                }
            }
        } catch (e: Exception) {
            OpenSourceTtsResult(false, detail = "TTS request failed: ${e.localizedMessage}")
        }
    }

    companion object {
        fun buildTtsJsonPayload(
            text: String,
            persona: VoicePersona,
            voiceCloneRef: String
        ): String {
            return JSONObject().apply {
                put("input", text.take(480))
                put("persona", persona.displayName)
                put("voice", if (persona == VoicePersona.AETHER) "aether_male" else "aethra_female")
                if (voiceCloneRef.isNotBlank()) {
                    put("reference_voice", voiceCloneRef)
                }
                put("response_format", "wav")
            }.toString()
        }
    }
}
