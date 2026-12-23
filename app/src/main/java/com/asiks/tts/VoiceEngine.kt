package com.asiks.tts

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File

private const val TAG = "AsiksTts"

/**
 * Keeps one Piper voice loaded. Switching the voice drops the old model, so only one model
 * (about 65 MB) is in memory at a time.
 */
class VoiceEngine(private val context: Context) {
    private var loaded: VoiceInfo? = null
    private var tts: OfflineTts? = null

    /** Loads [voice] unless it is loaded already. Returns the sample rate. */
    @Synchronized
    fun load(voice: VoiceInfo): Int {
        if (loaded != voice || tts == null) {
            tts?.release()
            tts = null
            val started = System.currentTimeMillis()
            val config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(
                        model = voice.modelAsset,
                        tokens = voice.tokensAsset,
                        dataDir = espeakDataDir().absolutePath,
                    ),
                    numThreads = 2,
                ),
            )
            tts = OfflineTts(assetManager = context.assets, config = config)
            loaded = voice
            Log.i(TAG, "loaded voice ${voice.id} in ${System.currentTimeMillis() - started} ms")
        }
        return tts!!.sampleRate()
    }

    /** Synthesizes [text] with the loaded voice and hands the samples to [onSamples]. */
    @Synchronized
    fun speak(text: String, speed: Float, onSamples: (FloatArray) -> Boolean) {
        val engine = tts ?: return
        engine.generateWithConfigAndCallback(
            text = text,
            config = GenerationConfig(sid = 0, speed = speed),
            callback = SamplesCallback(onSamples),
        )
    }

    /**
     * The native library calls invoke([F)Ljava/lang/Integer; through JNI. A Kotlin lambda has no
     * such method (Kotlin 2 compiles lambdas to invokedynamic with only invoke(Object)), so the
     * callback is a real class.
     */
    private class SamplesCallback(private val onSamples: (FloatArray) -> Boolean) :
        (FloatArray) -> Int {
        override fun invoke(samples: FloatArray): Int = if (onSamples(samples)) 1 else 0
    }

    /**
     * espeak-ng reads its phoneme data from files, not from the APK, so the data is copied to
     * the app's files directory once per app version.
     */
    private fun espeakDataDir(): File {
        val dir = File(context.filesDir, "espeak-ng-data")
        val marker = File(context.filesDir, "espeak-ng-data.version")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        if (dir.isDirectory && marker.isFile && marker.readText() == version.toString()) {
            return dir
        }
        dir.deleteRecursively()
        copyAssetTree("espeak-ng-data", dir)
        marker.writeText(version.toString())
        return dir
    }

    private fun copyAssetTree(path: String, target: File) {
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(path).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }
        target.mkdirs()
        for (child in children) {
            copyAssetTree("$path/$child", File(target, child))
        }
    }
}
