package com.asiks.tts

import android.content.ContentResolver
import android.provider.Settings
import java.util.Locale

/** One Piper voice packed in the APK under assets/voices/<id>/. */
data class VoiceInfo(val id: String, val label: String, val female: Boolean) {
    /** The name Android sees in TextToSpeech.getVoices(). */
    val voiceName: String get() = "de-DE-$id"
    val modelAsset: String get() = "voices/$id/model.onnx"
    val tokensAsset: String get() = "voices/$id/tokens.txt"
}

object Voices {
    /**
     * Settings.Global key holding the selected voice id. It is global because the sound settings
     * app and the apps that speak run in the foreground user, and the setting is the same for all.
     */
    const val SETTING_VOICE = "asiks_tts_voice"

    val GERMAN: Locale = Locale.GERMANY

    val ALL = listOf(
        VoiceInfo("kerstin", "Kerstin", female = true),
        VoiceInfo("thorsten", "Thorsten", female = false),
    )

    val DEFAULT: VoiceInfo = ALL.first { it.id == "thorsten" }

    fun byId(id: String?): VoiceInfo? = ALL.firstOrNull { it.id == id }

    fun byVoiceName(name: String?): VoiceInfo? = ALL.firstOrNull { it.voiceName == name }

    /** The voice chosen in the sound settings, or the default one. */
    fun selected(resolver: ContentResolver): VoiceInfo =
        byId(Settings.Global.getString(resolver, SETTING_VOICE)) ?: DEFAULT
}
