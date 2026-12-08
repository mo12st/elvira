package com.paperink.core.data.translate

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** What a translation request came back with. */
sealed interface TranslationOutcome {
    /** The text, and the two languages it went between. */
    data class Done(val text: String, val from: String, val to: String) : TranslationOutcome

    /** The text is already in the language being asked for. */
    data object SameLanguage : TranslationOutcome

    /** The model is not on the phone yet, and nobody has agreed to the download. */
    data class NeedsDownload(val approximateBytes: Long) : TranslationOutcome

    /** The person agreed, but the phone is not on Wi-Fi, so nothing was fetched. */
    data object NeedsWifi : TranslationOutcome

    /** There is no connection at all, so nothing could be fetched. */
    data object NoNetwork : TranslationOutcome

    /** Nothing came back: no connection, a language the model does not carry, or a failure. */
    data object Failed : TranslationOutcome
}

/**
 * Translation on the phone, with Google's ML Kit.
 *
 * The text being translated never leaves the device: ML Kit downloads a language model once and
 * runs it here, which is why this app can keep saying that a library never leaves the phone. The
 * model is only fetched when the person asks for a translation, and only over Wi-Fi, so a book
 * cannot spend his data by accident.
 */
class TranslationService(context: Context) {

    private val appContext = context.applicationContext

    companion object {
        /**
         * What one ML Kit language model weighs, near enough to tell someone what they are
         * agreeing to. It is the figure Google publishes for these models, not a measurement of
         * this phone's download.
         */
        const val MODEL_BYTES_APPROX = 30L * 1024 * 1024
    }

    /** True when the phone has any working connection. */
    fun isOnline(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** True when the phone is on Wi-Fi, which is the only network a model download is allowed on. */
    fun isOnWifi(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /** The language of a piece of text, as a two-letter code, or null when it cannot be told. */
    suspend fun identify(text: String): String? = try {
        val code = LanguageIdentification.getClient().identifyLanguage(text).awaitTask()
        code.takeIf { it != "und" }
    } catch (_: Throwable) {
        null
    }

    /**
     * Translates [text] into [target].
     *
     * A model download needs both things at once: the person's agreement, and a Wi-Fi connection.
     * Neither one alone is enough, so a book cannot spend his data because he once agreed, and
     * cannot fetch a model because he happened to be on Wi-Fi when he did not agree. When the
     * models are already on the phone, translating works offline with no network at all.
     */
    suspend fun translate(text: String, target: String, allowDownload: Boolean): TranslationOutcome {
        if (text.isBlank()) return TranslationOutcome.Failed
        val sourceCode = identify(text) ?: return TranslationOutcome.Failed
        val source = TranslateLanguage.fromLanguageTag(sourceCode) ?: return TranslationOutcome.Failed
        val destination = TranslateLanguage.fromLanguageTag(target) ?: TranslateLanguage.ENGLISH
        if (source == destination) return TranslationOutcome.SameLanguage

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(destination)
            .build()
        val translator = Translation.getClient(options)
        return try {
            val plan = planFor(
                modelsHere = modelsAreHere(source, destination),
                allowDownload = allowDownload,
                onWifi = isOnWifi(),
                online = isOnline(),
            )
            when (plan) {
                TranslationPlan.TRANSLATE -> Unit
                TranslationPlan.NO_NETWORK -> return TranslationOutcome.NoNetwork
                TranslationPlan.ASK_FIRST -> return TranslationOutcome.NeedsDownload(MODEL_BYTES_APPROX)
                TranslationPlan.WAIT_FOR_WIFI -> return TranslationOutcome.NeedsWifi
                TranslationPlan.DOWNLOAD_THEN_TRANSLATE -> {
                    // Both gates passed; the download conditions carry the Wi-Fi rule as well, so
                    // the platform refuses it even if the connection changes between the check
                    // above and the request itself.
                    val conditions = DownloadConditions.Builder()
                        .requireWifi()
                        .build()
                    translator.downloadModelIfNeeded(conditions).awaitTask()
                }
            }
            val translated = translator.translate(text).awaitTask()
            TranslationOutcome.Done(translated, source, destination)
        } catch (_: Throwable) {
            TranslationOutcome.Failed
        } finally {
            runCatching { translator.close() }
        }
    }

    /** True when both the source and the target models are already on the phone. */
    private suspend fun modelsAreHere(source: String, destination: String): Boolean {
        val manager = RemoteModelManager.getInstance()
        return try {
            val from = manager.isModelDownloaded(TranslateRemoteModel.Builder(source).build()).awaitTask()
            val to = manager.isModelDownloaded(TranslateRemoteModel.Builder(destination).build()).awaitTask()
            from && to
        } catch (_: Throwable) {
            // Not knowing is treated as "not here", so the download path keeps its two gates.
            false
        }
    }
}

/** What has to happen before text can be translated, decided in one place so it can be tested. */
internal enum class TranslationPlan {
    /** The models are here: translate, with no network involved. */
    TRANSLATE,
    DOWNLOAD_THEN_TRANSLATE,
    /** Agreed to nothing yet. */
    ASK_FIRST,
    /** Agreed, but not on Wi-Fi. */
    WAIT_FOR_WIFI,
    /** No connection at all. */
    NO_NETWORK,
}

internal fun planFor(
    modelsHere: Boolean,
    allowDownload: Boolean,
    onWifi: Boolean,
    online: Boolean,
): TranslationPlan = when {
    modelsHere -> TranslationPlan.TRANSLATE
    !online -> TranslationPlan.NO_NETWORK
    !allowDownload -> TranslationPlan.ASK_FIRST
    !onWifi -> TranslationPlan.WAIT_FOR_WIFI
    else -> TranslationPlan.DOWNLOAD_THEN_TRANSLATE
}

/** Waits for a Play Services task without pulling in another library for it. */
private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value -> if (continuation.isActive) continuation.resume(value) }
    addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
    addOnCanceledListener { if (continuation.isActive) continuation.cancel() }
}
