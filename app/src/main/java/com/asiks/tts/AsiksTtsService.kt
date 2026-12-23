package com.asiks.tts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.util.Log

private const val TAG = "AsiksTts"
private const val LANG = "deu"

/**
 * Text-to-speech engine with the German Piper voices Kerstin and Thorsten.
 *
 * Every app gets the voice chosen in the sound settings ([Voices.SETTING_VOICE]).
 */
class AsiksTtsService : TextToSpeechService() {
    private lateinit var engine: VoiceEngine

    @Volatile
    private var stopRequested = false

    override fun onCreate() {
        engine = VoiceEngine(this)
        super.onCreate()
    }

    /**
     * German is the only language, but every language is reported as available: Android asks for
     * a default voice only for an available language, and the system language may be English.
     * Text in another language is then read with the German voice, which beats silence.
     */
    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int =
        if (lang == LANG && country == "DEU") TextToSpeech.LANG_COUNTRY_AVAILABLE
        else TextToSpeech.LANG_AVAILABLE

    override fun onGetLanguage(): Array<String> = arrayOf(LANG, "DEU", "")

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        runCatching { engine.load(Voices.selected(contentResolver)) }
            .onFailure { Log.e(TAG, "loading the voice failed", it) }
        return onIsLanguageAvailable(lang, country, variant)
    }

    override fun onGetVoices(): List<Voice> = Voices.ALL.map { voice ->
        Voice(
            voice.voiceName, Voices.GERMAN, Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL,
            /* requiresNetworkConnection= */ false,
            setOf(if (voice.female) "female" else "male"),
        )
    }

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (Voices.byVoiceName(voiceName) != null) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onLoadVoice(voiceName: String?): Int {
        val voice = Voices.byVoiceName(voiceName) ?: return TextToSpeech.ERROR
        return runCatching { engine.load(voice); TextToSpeech.SUCCESS }
            .getOrElse { Log.e(TAG, "loading $voiceName failed", it); TextToSpeech.ERROR }
    }

    /**
     * The engine only speaks German, so its voice is the default for every system language. Apps
     * that connect without asking for German (e.g. Settings on an English system) still get a
     * voice; the text they get spoken is theirs.
     */
    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String =
        Voices.selected(contentResolver).voiceName

    override fun onStop() {
        stopRequested = true
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        stopRequested = false
        val voice = pickVoice(request.voiceName)
        val sampleRate = try {
            engine.load(voice)
        } catch (e: RuntimeException) {
            Log.e(TAG, "loading ${voice.id} failed", e)
            callback.error(TextToSpeech.ERROR_SYNTHESIS)
            return
        }
        val text = request.charSequenceText?.toString().orEmpty()
        // speechRate is in percent, 100 = normal speed.
        val speed = (request.speechRate.takeIf { it > 0 } ?: 100) / 100f
        callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
        if (text.isBlank()) {
            callback.done()
            return
        }
        engine.speak(text, speed.coerceIn(0.5f, 2.0f)) { samples ->
            if (stopRequested) return@speak false
            val bytes = toPcm16(samples)
            var offset = 0
            while (offset < bytes.size) {
                val count = minOf(callback.maxBufferSize, bytes.size - offset)
                if (callback.audioAvailable(bytes, offset, count) != TextToSpeech.SUCCESS) {
                    return@speak false
                }
                offset += count
            }
            true
        }
        callback.done()
    }

    /**
     * Always the voice chosen in the sound settings. Android puts the default voice name it got
     * when the app connected into every request, so following the request would keep a running
     * app on the old voice after the user switched.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun pickVoice(requested: String?): VoiceInfo = Voices.selected(contentResolver)

    private fun toPcm16(samples: FloatArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val value = (samples[i].coerceIn(-1f, 1f) * 32767).toInt()
            bytes[2 * i] = value.toByte()
            bytes[2 * i + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
