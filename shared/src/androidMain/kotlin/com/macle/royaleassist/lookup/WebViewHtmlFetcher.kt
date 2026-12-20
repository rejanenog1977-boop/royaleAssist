package com.macle.royaleassist.lookup

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Fallback do L1: baixa uma página do RoyaleAPI DENTRO de um WebView oculto.
 *
 * Por que funciona: a requisição sai do Chromium do próprio WebView, com o mesmo TLS fingerprint,
 * o mesmo User-Agent e o mesmo CookieManager (cf_clearance) do WebView "Verify RoyaleAPI".
 * Não define User-Agent próprio de propósito: o padrão do WebView é exatamente o que o
 * cf_clearance espera.
 *
 * Devolve o HTML renderizado, ou null se continuar na página de desafio / der timeout
 * (nesse caso o chamador mantém o comportamento atual: CloudflareBlockedException).
 */
class WebViewHtmlFetcher(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex() // um carregamento por vez no mesmo WebView
    private var webView: WebView? = null
    @Volatile private var pageFinished = false

    suspend fun fetch(url: String, timeoutMs: Long = 15_000, pollMs: Long = 600): String? =
        mutex.withLock {
            withContext(Dispatchers.Main) {
                val wv = ensureWebView()
                pageFinished = false
                wv.loadUrl(url)
                try {
                    withTimeoutOrNull(timeoutMs) {
                        var html: String? = null
                        while (html == null) {
                            delay(pollMs)
                            if (!pageFinished) continue
                            html = readHtmlIfReady(wv)
                        }
                        html
                    }
                } finally {
                    wv.stopLoading()
                }
            }
        }

    /** Libera o WebView. Chame ao encerrar o serviço/overlay, se quiser. */
    fun close() {
        webView?.destroy()
        webView = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebView(): WebView {
        webView?.let { return it }
        val wv = WebView(appContext)
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                pageFinished = true
            }
        }
        webView = wv
        return wv
    }

    /** HTML do DOM atual se NÃO for a página de desafio; senão null. */
    private suspend fun readHtmlIfReady(wv: WebView): String? = suspendCancellableCoroutine { cont ->
        val js = """
            (function () {
              var t = (document.title || '').toLowerCase();
              var titles = ['just a moment', 'um momento', 'un momento', 'un instant', 'einen moment',
                            'attention required', 'checking your browser'];
              var byTitle = titles.some(function (x) { return t.indexOf(x) >= 0; });
              var byDom = !!document.querySelector(
                '#challenge-stage, #challenge-form, #challenge-running, #challenge-error-text, [id^="cf-chl-widget"]');
              return JSON.stringify({
                challenge: byTitle || byDom,
                html: document.documentElement ? document.documentElement.outerHTML : ''
              });
            })()
        """.trimIndent()
        wv.evaluateJavascript(js) { raw ->
            if (!cont.isActive) return@evaluateJavascript
            val html = try {
                if (raw.isNullOrBlank() || raw == "null") null
                else {
                    // evaluateJavascript devolve uma string JSON que contém outro JSON
                    val inner = JSONTokener(raw).nextValue() as? String
                    val o = inner?.let { JSONObject(it) }
                    if (o == null || o.optBoolean("challenge")) null
                    else o.optString("html").takeIf { it.length > 500 }
                }
            } catch (_: Exception) {
                null
            }
            cont.resume(html)
        }
    }
}
