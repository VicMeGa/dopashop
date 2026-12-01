package com.ejemplo.miapp.ui.payments

import android.annotation.SuppressLint
import android.app.Dialog
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ejemplo.miapp.BuildConfig

sealed interface PaymentWebViewResult {
    data class Order(val orderId: Long) : PaymentWebViewResult
    data object Cards : PaymentWebViewResult
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PaymentWebViewScreen(
    url: String,
    fallbackOrderId: Long,
    onBack: () -> Unit,
    onResult: (PaymentWebViewResult) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var popupDialog by remember { mutableStateOf<Dialog?>(null) }
    var handled by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun handleUrl(target: String): Boolean {
        val uri = runCatching { Uri.parse(target) }.getOrNull() ?: return false
        if (uri.scheme != "dopashop" || uri.host != "payment-result") return false
        if (handled) return true
        handled = true
        val segments = uri.pathSegments
        when (segments.firstOrNull()) {
            "order" -> {
                val orderId = segments.getOrNull(1)?.toLongOrNull() ?: fallbackOrderId
                if (orderId > 0) {
                    onResult(PaymentWebViewResult.Order(orderId))
                } else {
                    onBack()
                }
            }

            "cards" -> onResult(PaymentWebViewResult.Cards)
            else -> onBack()
        }
        webView?.stopLoading()
        return true
    }

    fun buildWebView(isPopup: Boolean): WebView {
        return WebView(context).apply {
            setBackgroundColor(AndroidColor.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportMultipleWindows(true)
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val target = request?.url?.toString() ?: return false
                    if (handleUrl(target)) return true
                    val scheme = request.url.scheme ?: return true
                    return scheme != "http" && scheme != "https" && scheme != "about"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!isPopup) isLoading = false
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (!isPopup && request?.isForMainFrame == true) {
                        isLoading = false
                        errorMessage = "No se pudo cargar la página de pago."
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    val message = resultMsg ?: return false
                    val transport = message.obj as? WebView.WebViewTransport
                        ?: return false

                    popupDialog?.dismiss()
                    val popup = buildWebView(isPopup = true)
                    val dialog = Dialog(context).apply {
                        setContentView(
                            popup,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        setOnDismissListener { popup.destroy() }
                    }
                    popupDialog = dialog
                    dialog.show()

                    transport.webView = popup
                    message.sendToTarget()
                    return true
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            popupDialog?.dismiss()
            webView?.destroy()
        }
    }

    BackHandler { onBack() }

    if (url.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "No se pudo abrir la página de pago.", fontSize = 16.sp)
                TextButton(onClick = onBack) { Text("Volver") }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
                buildWebView(isPopup = false).also { view ->
                    webView = view
                    view.loadUrl(url)
                }
            }
        )

        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            )
        }

        errorMessage?.let { message ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = message, fontSize = 16.sp)
                    TextButton(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            webView?.reload()
                        }
                    ) {
                        Text("Reintentar")
                    }
                    TextButton(onClick = onBack) { Text("Volver") }
                }
            }
        }
    }
}
