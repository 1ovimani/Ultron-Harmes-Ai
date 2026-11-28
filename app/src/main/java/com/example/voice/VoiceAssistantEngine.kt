package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

private const val VOICE_TAG = "VoiceAssistantEngine"

data class VoiceEngineState(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val synthesizingVoice: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val speechAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val activeVoiceProvider: String = "Device TTS",
    val elevenLabsConfig: ElevenLabsConfig = ElevenLabsConfig(),
    val lastVoiceError: String? = null
)

class VoiceAssistantEngine(
    context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val elevenLabsClient = ElevenLabsTtsClient(appContext)

    private val initialElevenLabsConfig = elevenLabsClient.loadConfig()

    private val _state = MutableStateFlow(
        VoiceEngineState(
            speechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext),
            activeVoiceProvider = if (initialElevenLabsConfig.isActive) "ElevenLabs" else "Device TTS",
            elevenLabsConfig = initialElevenLabsConfig
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeElevenLabsJob: Job? = null
    private var currentPitch = 1.02f
    private var currentRate = 1.08f

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tts = textToSpeech
                val localeResult = tts?.setLanguage(Locale.getDefault())
                if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
                    localeResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setPitch(currentPitch)
                tts?.setSpeechRate(currentRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            speaking = true,
                            activeVoiceProvider = "Device TTS"
                        )
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(speaking = false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(speaking = false)
                    }
                })
                _state.value = _state.value.copy(ttsReady = true)
            } else {
                Log.w(VOICE_TAG, "TextToSpeech initialization failed with status: $status")
                _state.value = _state.value.copy(ttsReady = false)
            }
        }
    }

    fun updateVoiceTuning(pitch: Float, rate: Float) {
        currentPitch = pitch.coerceIn(0.5f, 2.0f)
        currentRate = rate.coerceIn(0.5f, 2.0f)
        textToSpeech?.setPitch(currentPitch)
        textToSpeech?.setSpeechRate(currentRate)
    }

    fun saveElevenLabsConfig(
        enabled: Boolean,
        apiKey: String,
        voiceId: String,
        modelId: String
    ): ElevenLabsConfig {
        val saved = elevenLabsClient.saveConfig(
            ElevenLabsConfig(
                enabled = enabled,
                apiKey = apiKey,
                voiceId = voiceId,
                modelId = modelId
            )
        )
        _state.value = _state.value.copy(
            elevenLabsConfig = saved,
            activeVoiceProvider = if (saved.isActive) "ElevenLabs" else "Device TTS",
            lastVoiceError = null
        )
        return saved
    }

    fun speak(text: String) {
        val clean = sanitizeForSpeech(text)
        if (clean.isEmpty()) return

        val config = _state.value.elevenLabsConfig
        if (config.isActive) {
            speakWithElevenLabs(clean, config, fallbackToLocalOnError = true)
        } else {
            stopElevenLabsPlayback()
            speakLocally(clean)
        }
    }

    fun testElevenLabsVoice(
        apiKey: String,
        voiceId: String,
        modelId: String,
        sampleText: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val clean = sanitizeForSpeech(sampleText).ifEmpty {
            "Ultron Harmes voice core calibrated with ElevenLabs. All systems online."
        }
        val saved = saveElevenLabsConfig(
            enabled = true,
            apiKey = apiKey,
            voiceId = voiceId,
            modelId = modelId
        )
        speakWithElevenLabs(
            text = clean,
            config = saved,
            fallbackToLocalOnError = false,
            onResult = onResult
        )
    }

    private fun speakWithElevenLabs(
        text: String,
        config: ElevenLabsConfig,
        fallbackToLocalOnError: Boolean,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        stopSpeaking()
        activeElevenLabsJob = engineScope.launch {
            _state.value = _state.value.copy(
                synthesizingVoice = true,
                lastVoiceError = null,
                activeVoiceProvider = "ElevenLabs"
            )
            val result = elevenLabsClient.synthesizeToMp3(text, config)
            result.fold(
                onSuccess = { audioFile ->
                    _state.value = _state.value.copy(synthesizingVoice = false)
                    playAudioFile(audioFile, onResult)
                },
                onFailure = { error ->
                    val message = "ElevenLabs: ${error.localizedMessage ?: "Voice synthesis failed."}"
                    Log.w(VOICE_TAG, message, error)
                    _state.value = _state.value.copy(
                        synthesizingVoice = false,
                        speaking = false,
                        lastVoiceError = message
                    )
                    onResult(Result.failure(error))
                    if (fallbackToLocalOnError) {
                        speakLocally(text)
                    }
                }
            )
        }
    }

    private fun playAudioFile(file: File, onResult: (Result<Unit>) -> Unit) {
        mainHandler.post {
            releaseMediaPlayer()
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    setOnPreparedListener { mp ->
                        _state.value = _state.value.copy(
                            speaking = true,
                            activeVoiceProvider = "ElevenLabs"
                        )
                        mp.start()
                        onResult(Result.success(Unit))
                    }
                    setOnCompletionListener {
                        _state.value = _state.value.copy(speaking = false)
                        releaseMediaPlayer()
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.e(VOICE_TAG, "MediaPlayer error: what=$what extra=$extra")
                        _state.value = _state.value.copy(
                            speaking = false,
                            lastVoiceError = "ElevenLabs: Failed to play synthesized audio (code $what)."
                        )
                        releaseMediaPlayer()
                        onResult(Result.failure(IllegalStateException("Audio playback failed (code $what).")))
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
            } catch (e: Exception) {
                Log.e(VOICE_TAG, "Failed to start MediaPlayer", e)
                _state.value = _state.value.copy(
                    speaking = false,
                    lastVoiceError = "ElevenLabs: ${e.localizedMessage ?: "Audio playback failed."}"
                )
                releaseMediaPlayer()
                onResult(Result.failure(e))
            }
        }
    }

    private fun speakLocally(clean: String) {
        val tts = textToSpeech ?: return
        if (!_state.value.ttsReady) return
        tts.setPitch(currentPitch)
        tts.setSpeechRate(currentRate)
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    private fun sanitizeForSpeech(text: String): String =
        text.replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()

    private fun stopElevenLabsPlayback() {
        activeElevenLabsJob?.cancel()
        activeElevenLabsJob = null
        releaseMediaPlayer()
        if (_state.value.synthesizingVoice) {
            _state.value = _state.value.copy(synthesizingVoice = false)
        }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.reset()
                mp.release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }

    fun stopSpeaking() {
        stopElevenLabsPlayback()
        textToSpeech?.stop()
        _state.value = _state.value.copy(speaking = false, synthesizingVoice = false)
    }

    fun startListening() {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.value = _state.value.copy(
                    listening = false,
                    speechAvailable = false,
                    lastVoiceError = "On-device speech recognition is unavailable on this device. Use the command console below."
                )
                return@post
            }

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _state.value = _state.value.copy(
                                listening = true,
                                partialTranscript = "",
                                rmsLevel = 0.15f,
                                lastVoiceError = null
                            )
                        }

                        override fun onBeginningOfSpeech() {
                            _state.value = _state.value.copy(listening = true)
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            _state.value = _state.value.copy(rmsLevel = normalized)
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
                        }

                        override fun onError(error: Int) {
                            val message = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "Speech service network error."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the core and speak again."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer busy — try again."
                                else -> "Voice capture stopped (code $error)."
                            }
                            _state.value = _state.value.copy(
                                listening = false,
                                rmsLevel = 0f,
                                lastVoiceError = message
                            )
                        }

                        override fun onResults(results: Bundle?) {
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull()?.trim().orEmpty()
                            _state.value = _state.value.copy(
                                listening = false,
                                rmsLevel = 0f,
                                partialTranscript = ""
                            )
                            if (best.isNotEmpty()) {
                                onFinalTranscript(best)
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                _state.value = _state.value.copy(partialTranscript = partial)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }

                val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                speechRecognizer?.startListening(recognizerIntent)
            } catch (e: Exception) {
                Log.e(VOICE_TAG, "Failed to start speech recognizer", e)
                _state.value = _state.value.copy(
                    listening = false,
                    lastVoiceError = e.localizedMessage ?: "Failed to start microphone."
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
        }
    }

    fun clearVoiceError() {
        _state.value = _state.value.copy(lastVoiceError = null)
    }

    fun destroy() {
        activeElevenLabsJob?.cancel()
        engineScope.cancel()
        mainHandler.post {
            releaseMediaPlayer()
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {
            }
            try {
                textToSpeech?.stop()
                textToSpeech?.shutdown()
                textToSpeech = null
            } catch (_: Exception) {
            }
        }
    }
}
