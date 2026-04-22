package com.alter.cbtjournal.data.stt

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSpeechEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _partialResult = MutableStateFlow("")
    val partialResult: StateFlow<String> = _partialResult.asStateFlow()

    private val _finalResult = MutableStateFlow("")
    val finalResult: StateFlow<String> = _finalResult.asStateFlow()

    private val _isReady = MutableStateFlow(SpeechRecognizer.isRecognitionAvailable(context))
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var accumulatedText = StringBuilder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var consecutiveErrors = 0

    @Volatile
    private var shouldListen = false

    @Volatile
    private var waitingForFinalResult = false

    private val recognitionIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val texts = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = texts?.firstOrNull() ?: return
            val full = if (accumulatedText.isNotEmpty()) {
                "${accumulatedText} $partial"
            } else {
                partial
            }
            _partialResult.value = full
        }

        override fun onResults(results: Bundle?) {
            val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val segment = texts?.firstOrNull()
            if (!segment.isNullOrBlank()) {
                if (accumulatedText.isNotEmpty()) accumulatedText.append(" ")
                accumulatedText.append(segment)
                _partialResult.value = accumulatedText.toString()
            }
            if (waitingForFinalResult) {
                waitingForFinalResult = false
                val result = accumulatedText.toString()
                _finalResult.value = result
                _partialResult.value = result
                return
            }
            if (shouldListen) {
                speechRecognizer?.startListening(recognitionIntent)
            }
        }

        override fun onError(error: Int) {
            if (waitingForFinalResult) {
                waitingForFinalResult = false
                val result = accumulatedText.toString()
                _finalResult.value = result
                _partialResult.value = result
                return
            }
            if (!shouldListen) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    speechRecognizer?.startListening(recognitionIntent)
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> {
                    consecutiveErrors++
                    if (consecutiveErrors <= 5) {
                        val delay = (consecutiveErrors * 1000L).coerceAtMost(5000L)
                        mainHandler.postDelayed({
                            if (shouldListen) {
                                speechRecognizer?.startListening(recognitionIntent)
                            }
                        }, delay)
                    }
                }
                else -> {}
            }
        }
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else mainHandler.post(action)
    }

    fun startListening() {
        runOnMain {
            accumulatedText.clear()
            _partialResult.value = ""
            _finalResult.value = ""
            shouldListen = true
            waitingForFinalResult = false
            consecutiveErrors = 0

            try { speechRecognizer?.destroy() } catch (_: Throwable) {}
            speechRecognizer = null

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(listener)
            speechRecognizer = recognizer
            recognizer.startListening(recognitionIntent)
        }
    }

    fun stopListening() {
        runOnMain {
            shouldListen = false
            waitingForFinalResult = true
            try { speechRecognizer?.stopListening() } catch (_: Throwable) {}
            mainHandler.postDelayed({
                if (waitingForFinalResult) {
                    waitingForFinalResult = false
                    val result = accumulatedText.toString()
                    _finalResult.value = result
                    _partialResult.value = result
                }
            }, 2000)
        }
    }

    fun cancel() {
        runOnMain {
            shouldListen = false
            waitingForFinalResult = false
            try { speechRecognizer?.cancel() } catch (_: Throwable) {}
        }
    }

    fun release() {
        runOnMain {
            shouldListen = false
            waitingForFinalResult = false
            mainHandler.removeCallbacksAndMessages(null)
            try { speechRecognizer?.destroy() } catch (_: Throwable) {}
            speechRecognizer = null
            accumulatedText.clear()
            _partialResult.value = ""
            _finalResult.value = ""
        }
    }
}
