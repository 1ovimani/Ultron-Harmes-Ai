package com.example.voice

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val ELEVEN_TAG = "ElevenLabsTtsClient"
private const val PREFS_NAME = "ultron_elevenlabs_prefs"
private const val KEY_ENABLED = "enabled"
private const val KEY_API_KEY = "api_key"
private const val KEY_VOICE_ID = "voice_id"
private const val KEY_MODEL_ID = "model_id"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

enum class ElevenLabsModel(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    MULTILINGUAL_V2(
        id = "eleven_multilingual_v2",
        displayName = "Multilingual v2",
        subtitle = "Best for Bengali, Hindi & English"
    ),
    FLASH_V2_5(
        id = "eleven_flash_v2_5",
        displayName = "Flash v2.5",
        subtitle = "Ultra-fast response latency"
    );

    companion object {
        fun fromId(raw: String): ElevenLabsModel =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MULTILINGUAL_V2
    }
}

data class ElevenLabsConfig(
    val enabled: Boolean = false,
    val apiKey: String = "",
    val voiceId: String = "",
    val modelId: String = ElevenLabsModel.MULTILINGUAL_V2.id
) {
    val isConfigured: Boolean
        get() = apiKey.trim().isNotEmpty() && voiceId.trim().isNotEmpty()

    val isActive: Boolean
        get() = enabled && isConfigured
}

class ElevenLabsTtsClient(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun loadConfig(): ElevenLabsConfig {
        val defaultKey = sanitizeDefault(BuildConfig.ELEVENLABS_API_KEY)
        val defaultVoiceId = sanitizeDefault(BuildConfig.ELEVENLABS_VOICE_ID)

        val savedKey = prefs.getString(KEY_API_KEY, null)?.trim()
        val savedVoiceId = prefs.getString(KEY_VOICE_ID, null)?.trim()
        val apiKey = if (savedKey.isNullOrEmpty()) defaultKey else savedKey
        val voiceId = if (savedVoiceId.isNullOrEmpty()) defaultVoiceId else savedVoiceId

        val defaultEnabled = defaultKey.isNotEmpty() && defaultVoiceId.isNotEmpty()
        val enabled = if (prefs.contains(KEY_ENABLED)) {
            prefs.getBoolean(KEY_ENABLED, false)
        } else {
            defaultEnabled
        }
        val modelId = prefs.getString(KEY_MODEL_ID, ElevenLabsModel.MULTILINGUAL_V2.id)
            ?.takeIf { it.isNotBlank() }
            ?: ElevenLabsModel.MULTILINGUAL_V2.id

        return ElevenLabsConfig(
            enabled = enabled,
            apiKey = apiKey,
            voiceId = voiceId,
            modelId = modelId
        )
    }

    fun saveConfig(config: ElevenLabsConfig): ElevenLabsConfig {
        val clean = config.copy(
            apiKey = config.apiKey.trim(),
            voiceId = config.voiceId.trim(),
            modelId = ElevenLabsModel.fromId(config.modelId).id
        )
        prefs.edit()
            .putBoolean(KEY_ENABLED, clean.enabled)
            .putString(KEY_API_KEY, clean.apiKey)
            .putString(KEY_VOICE_ID, clean.voiceId)
            .putString(KEY_MODEL_ID, clean.modelId)
            .apply()
        return clean
    }

    suspend fun synthesizeToMp3(text: String, config: ElevenLabsConfig): Result<File> =
        withContext(Dispatchers.IO) {
            val apiKey = config.apiKey.trim()
            val voiceId = config.voiceId.trim()
            val cleanText = text.trim().take(2400)

            if (apiKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("ElevenLabs API key is empty. Enter your API key in Voice Core Studio.")
                )
            }
            if (voiceId.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("ElevenLabs Voice ID is empty. Enter a valid Voice ID in Voice Core Studio.")
                )
            }
            if (cleanText.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Nothing to speak."))
            }

            try {
                val encodedVoiceId = Uri.encode(voiceId)
                val url = "https://api.elevenlabs.io/v1/text-to-speech/$encodedVoiceId?output_format=mp3_44100_128"

                val payload = JSONObject().apply {
                    put("text", cleanText)
                    put("model_id", ElevenLabsModel.fromId(config.modelId).id)
                    put(
                        "voice_settings",
                        JSONObject().apply {
                            put("stability", 0.48)
                            put("similarity_boost", 0.78)
                        }
                    )
                }

                val request = Request.Builder()
                    .url(url)
                    .addHeader("xi-api-key", apiKey)
                    .addHeader("Accept", "audio/mpeg")
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val bodyBytes = response.body?.bytes()
                    if (!response.isSuccessful) {
                        val rawError = bodyBytes?.toString(Charsets.UTF_8).orEmpty()
                        val parsedDetail = parseApiError(rawError)
                        val friendlyMessage = when (response.code) {
                            401 -> parsedDetail ?: "Invalid ElevenLabs API key (HTTP 401)."
                            403 -> parsedDetail ?: "ElevenLabs API key lacks TTS permission (HTTP 403)."
                            404 -> parsedDetail ?: "ElevenLabs Voice ID '$voiceId' not found (HTTP 404)."
                            422 -> parsedDetail ?: "Invalid ElevenLabs voice/model parameters (HTTP 422)."
                            429 -> parsedDetail ?: "ElevenLabs quota exceeded or rate limited (HTTP 429)."
                            else -> parsedDetail ?: "ElevenLabs request failed (HTTP ${response.code})."
                        }
                        Log.w(ELEVEN_TAG, "TTS failed (${response.code}): $rawError")
                        return@withContext Result.failure(IllegalStateException(friendlyMessage))
                    }

                    if (bodyBytes == null || bodyBytes.isEmpty()) {
                        return@withContext Result.failure(
                            IllegalStateException("ElevenLabs returned empty audio.")
                        )
                    }

                    val outFile = File(appContext.cacheDir, "ultron_elevenlabs_${System.currentTimeMillis()}.mp3")
                    outFile.writeBytes(bodyBytes)
                    cleanupOldCacheFiles(keepFile = outFile)
                    Result.success(outFile)
                }
            } catch (e: Exception) {
                Log.e(ELEVEN_TAG, "ElevenLabs network/synthesis error", e)
                Result.failure(
                    IllegalStateException(e.localizedMessage ?: "Network error contacting ElevenLabs.")
                )
            }
        }

    private fun parseApiError(raw: String): String? {
        if (raw.isBlank()) return null
        return try {
            val json = JSONObject(raw)
            val detail = json.opt("detail")
            when (detail) {
                is JSONObject -> detail.optString("message").takeIf { it.isNotBlank() }
                is String -> detail.takeIf { it.isNotBlank() }
                else -> json.optString("message").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanupOldCacheFiles(keepFile: File) {
        try {
            appContext.cacheDir.listFiles { file ->
                file.name.startsWith("ultron_elevenlabs_") && file.name != keepFile.name
            }?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    private fun sanitizeDefault(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed.startsWith("YOUR_", ignoreCase = true)) "" else trimmed
    }
}
