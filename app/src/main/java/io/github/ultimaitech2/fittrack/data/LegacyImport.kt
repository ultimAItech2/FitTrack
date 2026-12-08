package io.github.ultimaitech2.fittrack.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import io.github.ultimaitech2.fittrack.domain.parseBackup
import io.github.ultimaitech2.fittrack.model.AppState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/**
 * Brings over the data of the earlier version of the Android app, which ran
 * the web app in a WebView and kept everything in its localStorage under
 * "fittrack:v1" on the origin https://localhost.
 *
 * A hidden WebView opens an empty page with that origin (no request is made:
 * the page comes from a string) and reads the value. Runs once, until it has
 * either found data or confirmed there is none. Can be removed once no phone
 * runs a version before 2.0 any more.
 */
object LegacyImport {
    private const val PREFS = "legacy_import"
    private const val DONE = "done"
    private const val ORIGIN = "https://localhost/"
    private const val TIMEOUT_MS = 5000L

    fun needed(context: Context, store: Store): Boolean =
        !store.hasData() && !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DONE, false)

    fun markDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(DONE, true).apply()
    }

    /**
     * Reads the old data on the main thread. [done] gets the state when there
     * was readable data, null when there was none, and is not called again.
     * [failed] is called instead when the WebView could not be used; the
     * import is then tried again at the next start.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun read(context: Context, done: (AppState?) -> Unit, failed: () -> Unit) {
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        var webView: WebView? = null
        fun finish(block: () -> Unit) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            webView?.destroy()
            block()
        }
        try {
            val view = WebView(context.applicationContext)
            webView = view
            view.settings.javaScriptEnabled = true
            view.settings.domStorageEnabled = true
            view.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    view.evaluateJavascript("(function(){try{return localStorage.getItem('fittrack:v1');}catch(e){return null;}})()") { result ->
                        finish { done(decode(result) { raw -> keepUnreadable(context, raw) }) }
                    }
                }
            }
            handler.postDelayed({ finish(failed) }, TIMEOUT_MS)
            view.loadDataWithBaseURL(ORIGIN, "<!doctype html><title>FitTrack</title>", "text/html", "utf-8", null)
        } catch (e: Throwable) {
            // No WebView on this device: there cannot be any old data either.
            finish { done(null) }
        }
    }

    /** evaluateJavascript hands over the value as JSON: "null" or a quoted string. */
    internal fun decode(result: String?, unreadable: (String) -> Unit = {}): AppState? {
        if (result == null || result == "null") return null
        val text = runCatching { (Json.parseToJsonElement(result) as? JsonPrimitive)?.takeIf { it.isString }?.content }.getOrNull()
            ?: return null
        return runCatching { parseBackup(text) }.getOrElse {
            unreadable(text)
            null
        }
    }

    /** Old data that could not be read is kept in the app's files rather than lost. */
    private fun keepUnreadable(context: Context, text: String) {
        runCatching { java.io.File(context.filesDir, "legacy-localstorage.json").writeText(text) }
    }
}
