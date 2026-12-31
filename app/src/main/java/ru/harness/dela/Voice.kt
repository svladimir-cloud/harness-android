package ru.harness.dela

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

// Голосовой ввод внутри приложения (SpeechRecognizer), а не чужим окном распознавания:
// текст виден в поле по ходу речи, и всё работает поверх экрана блокировки (чужое
// окно туда не выходит). Распознаёт системный сервис речи (на телефоне с Google —
// Google; русский можно скачать для работы без сети). Нужно разрешение на микрофон;
// на заблокированном экране его не спросить — сначала разблокировка.
//
// Возвращает «нажать микрофон»: слушать или, если уже слушает, остановить.
// onText — итог: распознанный текст (он уже в поле) или null (отмена, тишина, ошибка;
// ошибка — в ctl.error).
@Composable
fun rememberVoiceInput(ctl: CaptureController, source: String, onText: (String?) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val done by rememberUpdatedState(onText)
    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(recognizer) { onDispose { recognizer?.destroy() } }

    // Остановка уже просили: если распознаватель так и не ответил (бывает после
    // остановки до начала речи), следующее нажатие отменяет совсем.
    val stopAsked = remember { booleanArrayOf(false) }
    val baseText = remember { arrayOf("") }
    // Что голос последним поставил в поле. Поле стало другим — человек начал печатать:
    // голос больше не трогает текст (иначе распознанное стирало напечатанное).
    val shown = remember { arrayOf("") }
    fun voiceSet(t: String) { if (ctl.text == shown[0]) { ctl.text = t; shown[0] = t } }
    val retried = remember { booleanArrayOf(false) }

    fun finish(spoken: String?, status: String? = null) {
        ctl.listening = false
        stopAsked[0] = false
        Usage.log(context, "capture.voice", "source" to source, "ok" to (spoken != null), "status" to status)
        done(spoken)
    }

    fun begin() {
        val r = recognizer ?: return
        val base = ctl.text
        baseText[0] = base
        shown[0] = base
        ctl.error = null
        ctl.listening = true
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partial: Bundle?) {
                if (!ctl.listening) return
                first(partial)?.let { voiceSet(appendSpoken(base, it)) }
            }
            override fun onResults(results: Bundle?) {
                if (!ctl.listening) return
                retried[0] = false
                val spoken = first(results)
                voiceSet(if (spoken != null) appendSpoken(base, spoken) else base)
                finish(spoken)
            }
            override fun onError(error: Int) {
                if (!ctl.listening) return
                voiceSet(base)
                // Прежний распознаватель ещё не отпустил сервис (повторный вызов помощника) —
                // одна повторная попытка.
                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && !retried[0]) {
                    retried[0] = true
                    r.cancel()
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ if (ctl.listening) begin() }, 400)
                    return
                }
                retried[0] = false
                when (error) {
                    // Ничего не сказано — как отмена.
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_CLIENT -> finish(null, "silence")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                        ctl.error = "Нет сети для распознавания — скачайте русский язык для офлайн-распознавания или наберите текст"
                        finish(null, "network")
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        ctl.error = "Нет доступа к микрофону"
                        finish(null, "permission")
                    }
                    else -> {
                        ctl.error = "Не удалось распознать речь — попробуйте ещё раз или наберите текст"
                        finish(null, "error$error")
                    }
                }
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        )
    }

    // Нажали на поле во время записи — отменить распознавание (stop мог бы так и не ответить),
    // текст в поле оставить как есть, без автоотправки.
    ctl.stopVoiceForTyping = {
        if (ctl.listening) {
            recognizer?.cancel()
            finish(null, "typing")
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else {
            ctl.error = "Разрешите доступ к микрофону, чтобы записывать голосом"
            finish(null, "denied")
        }
    }

    return {
        when {
            ctl.listening && stopAsked[0] -> {
                recognizer?.cancel()
                voiceSet(baseText[0])
                finish(null, "cancel")
            }
            ctl.listening -> {
                stopAsked[0] = true
                recognizer?.stopListening()
            }
            recognizer == null -> {
                ctl.error = "Распознавание речи на телефоне недоступно — наберите текст"
                finish(null, "unavailable")
            }
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> begin()
            else -> {
                // Окно разрешения на экране блокировки не показать — сначала разблокировать.
                val activity = context.findActivity()
                val keyguard = context.getSystemService(KeyguardManager::class.java)
                if (activity != null && keyguard?.isKeyguardLocked == true) {
                    keyguard.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = permission.launch(Manifest.permission.RECORD_AUDIO)
                        override fun onDismissCancelled() {
                            ctl.error = "Разблокируйте телефон и разрешите микрофон — один раз"
                            finish(null, "locked")
                        }
                    })
                } else permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}

fun isLocked(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

private fun first(b: Bundle?): String? =
    b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull { it.isNotBlank() }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
