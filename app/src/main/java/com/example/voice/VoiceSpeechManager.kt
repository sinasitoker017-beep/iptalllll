package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceSpeechManager"

class VoiceSpeechManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var currentLanguageTag = "tr-TR"
    private var currentSpeechRate = 1.05f

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _speechRecognitionAvailable = MutableStateFlow(
        SpeechRecognizer.isRecognitionAvailable(context)
    )
    val speechRecognitionAvailable: StateFlow<Boolean> = _speechRecognitionAvailable.asStateFlow()

    private val _ttsAvailable = MutableStateFlow(false)
    val ttsAvailable: StateFlow<Boolean> = _ttsAvailable.asStateFlow()

    private val _ttsPreferredLanguageSupported = MutableStateFlow(false)
    val ttsPreferredLanguageSupported: StateFlow<Boolean> = _ttsPreferredLanguageSupported.asStateFlow()

    private val _ttsLanguageStatusText = MutableStateFlow("Başlatılıyor")
    val ttsLanguageStatusText: StateFlow<String> = _ttsLanguageStatusText.asStateFlow()

    private val _recognizedResults = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val recognizedResults: SharedFlow<String> = _recognizedResults.asSharedFlow()

    private val _voiceErrors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val voiceErrors: SharedFlow<String> = _voiceErrors.asSharedFlow()

    private val _speechFinished = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val speechFinished: SharedFlow<Unit> = _speechFinished.asSharedFlow()

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                applyLanguage(currentLanguageTag)
                tts?.setSpeechRate(currentSpeechRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speechFinished.tryEmit(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                _ttsAvailable.value = true
            } else {
                isTtsReady = false
                _ttsAvailable.value = false
                _ttsPreferredLanguageSupported.value = false
                _ttsLanguageStatusText.value = "TTS motoru bulunamadı"
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun updateVoiceConfig(languageTag: String, speechRate: Float) {
        currentLanguageTag = languageTag
        currentSpeechRate = speechRate.coerceIn(0.6f, 1.8f)
        if (isTtsReady) {
            applyLanguage(languageTag)
            tts?.setSpeechRate(currentSpeechRate)
        }
    }

    private fun applyLanguage(languageTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(languageTag)
        val availability = engine.isLanguageAvailable(locale)
        when (availability) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                engine.language = locale
                _ttsPreferredLanguageSupported.value = true
                _ttsLanguageStatusText.value = "Hazır ($languageTag)"
            }
            TextToSpeech.LANG_MISSING_DATA -> {
                _ttsPreferredLanguageSupported.value = false
                _ttsLanguageStatusText.value = "Dil paketi eksik ($languageTag)"
                Log.w(TAG, "TTS language data missing for $languageTag")
            }
            else -> {
                _ttsPreferredLanguageSupported.value = false
                _ttsLanguageStatusText.value = "Desteklenmiyor ($languageTag)"
                Log.w(TAG, "TTS language $languageTag not supported on device (code=$availability)")
            }
        }
    }

    fun startListening(languageTag: String, preferOffline: Boolean) {
        stopSpeaking()

        mainHandler.post {
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            _speechRecognitionAvailable.value = available
            if (!available) {
                _voiceErrors.tryEmit("Bu cihazda sistem ses tanıma servisi bulunamadı.")
                return@post
            }

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _isListening.value = true
                            _partialTranscript.value = ""
                        }

                        override fun onBeginningOfSpeech() {}

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            _audioLevel.value = normalized
                        }

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {
                            _isListening.value = false
                            _audioLevel.value = 0f
                        }

                        override fun onError(error: Int) {
                            _isListening.value = false
                            _audioLevel.value = 0f
                            val errorMsg = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı hatası oluştu."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli."
                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Ağ tabanlı ses tanıma zaman aşımına uğradı."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Ses anlaşılamadı, lütfen tekrar deneyin."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Konuşma algılanmadı."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Ses tanıma servisi meşgul."
                                else -> "Ses tanıma hatası ($error)."
                            }
                            if (error != SpeechRecognizer.ERROR_CLIENT) {
                                _voiceErrors.tryEmit(errorMsg)
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            _isListening.value = false
                            _audioLevel.value = 0f
                            _partialTranscript.value = ""
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull()?.trim().orEmpty()
                            if (best.isNotEmpty()) {
                                _recognizedResults.tryEmit(best)
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull()?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                _partialTranscript.value = text
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    if (preferOffline) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _isListening.value = false
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _voiceErrors.tryEmit("Ses tanıma başlatılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _audioLevel.value = 0f
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening ignored", e)
            }
        }
    }

    /**
     * Returns true if utterance playback was successfully queued; false if TTS is unavailable or text is blank.
     */
    fun speak(text: String): Boolean {
        val cleanText = text
            .replace("**", "")
            .replace("`", "")
            .trim()
        if (!isTtsReady || cleanText.isBlank()) {
            return false
        }
        val utteranceId = UUID.randomUUID().toString()
        val result = tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.SUCCESS) {
            _isSpeaking.value = true
            return true
        }
        _isSpeaking.value = false
        return false
    }

    fun stopSpeaking() {
        if (_isSpeaking.value) {
            tts?.stop()
            _isSpeaking.value = false
        }
    }

    fun release() {
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
