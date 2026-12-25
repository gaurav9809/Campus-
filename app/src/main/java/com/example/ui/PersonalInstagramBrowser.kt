package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.InstagramReelClient
import java.net.URI

private const val INSTAGRAM_HOME_URL = "https://www.instagram.com/"
private const val INSTAGRAM_REELS_URL = "https://www.instagram.com/reels/"
private const val SAFE_DARK_MODE_JS =
    "try{" +
        "document.documentElement.style.colorScheme='dark';" +
        "if(!document.querySelector('meta[name=\"color-scheme\"]')){" +
        "var m=document.createElement('meta');m.name='color-scheme';m.content='dark';" +
        "(document.head||document.documentElement).appendChild(m);" +
        "}" +
        "}catch(e){}"

internal fun buildMobileChromeUserAgent(rawUa: String?): String {
    if (rawUa.isNullOrBlank()) {
        return "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
    return rawUa
        .replace("; wv)", ")")
        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

private fun isAllowedInstagramHostname(host: String): Boolean {
    val lower = host.lowercase()
    return lower == "instagram.com" ||
        lower.endsWith(".instagram.com") ||
        lower == "facebook.com" ||
        lower.endsWith(".facebook.com") ||
        lower == "meta.com" ||
        lower.endsWith(".meta.com") ||
        lower.endsWith(".cdninstagram.com") ||
        lower.endsWith(".fbcdn.net") ||
        lower.endsWith(".fbsbx.com") ||
        lower.endsWith(".instagramstatic.com")
}

private fun isAllowedPersonalInstagramHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        scheme == "https" && isAllowedInstagramHostname(host)
    } catch (_: Exception) {
        false
    }
}

private fun upgradeInstagramHttpToHttps(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme == "http" && isAllowedInstagramHostname(host)) {
            url.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        } else null
    } catch (_: Exception) {
        null
    }
}

/**
 * Device-local personal Instagram browser inside Loopin.
 * - Never reads, logs, intercepts, or uploads passwords, tokens, or cookies.
 * - No JavascriptInterface, no file/content access, HTTPS only, downloads blocked.
 * - Each user's session stays strictly sandboxed on their own device.
 * - Provides 1-tap sharing of the currently open Reel straight to Circle Reels.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PersonalInstagramBrowser(
    onShareReelUrl: (String) -> Unit,
    onOpenManualShare: () -> Unit,
    onOpenInstagramApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    var initialUrlForInstance by remember { mutableStateOf(INSTAGRAM_HOME_URL) }
    var currentUrl by remember { mutableStateOf(INSTAGRAM_HOME_URL) }
    var isLoading by remember { mutableStateOf(true) }
    var hasCommittedVisible by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }

    val detectedReel = remember(currentUrl) {
        InstagramReelClient.extractReelUrlFromSharedText(currentUrl)
    }

    fun navigateTo(url: String) {
        pageError = null
        isLoading = true
        hasCommittedVisible = false
        val wv = webViewRef
        if (wv != null) {
            wv.loadUrl(url)
        } else {
            initialUrlForInstance = url
            webViewInstanceKey++
        }
    }

    BackHandler(enabled = isFullScreen || canGoBack) {
        if (isFullScreen) {
            isFullScreen = false
        } else {
            webViewRef?.goBack()
        }
    }

    DisposableEffect(webViewInstanceKey) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Slim OLED black private browser toolbar (hidden in Full Screen mode)
        if (!isFullScreen) {
            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("ig_browser_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { navigateTo(INSTAGRAM_HOME_URL) },
                            modifier = Modifier.testTag("ig_browser_home_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = "Instagram home",
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { navigateTo(INSTAGRAM_REELS_URL) },
                            modifier = Modifier.testTag("ig_browser_reels_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = "Instagram Reels",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = {
                                pageError = null
                                isLoading = true
                                webViewRef?.reload() ?: run {
                                    initialUrlForInstance = currentUrl.ifBlank { INSTAGRAM_HOME_URL }
                                    webViewInstanceKey++
                                }
                            },
                            modifier = Modifier.testTag("ig_browser_reload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload Instagram",
                                tint = Color.White,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Dark",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { isFullScreen = true },
                            modifier = Modifier.testTag("ig_browser_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Full screen",
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.testTag("ig_browser_logout_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Log out and clear session",
                                tint = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        IconButton(
                            onClick = onOpenInstagramApp,
                            modifier = Modifier.testTag("ig_browser_open_app_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open Instagram app",
                                tint = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                    if (isLoading && pageError == null) {
                        LinearProgressIndicator(
                            progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black),
        ) {
            key(webViewInstanceKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            setBackgroundColor(android.graphics.Color.BLACK)
                            isFocusable = true
                            isFocusableInTouchMode = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            setDownloadListener { _, _, _, _, _ ->
                                // Downloads stay disabled inside Loopin.
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mediaPlaybackRequiresUserGesture = false
                                allowFileAccess = false
                                allowContentAccess = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                setSupportMultipleWindows(false)
                                javaScriptCanOpenWindowsAutomatically = false
                                builtInZoomControls = false
                                displayZoomControls = false
                                setSupportZoom(false)
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                userAgentString = buildMobileChromeUserAgent(userAgentString)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    @Suppress("DEPRECATION")
                                    forceDark = WebSettings.FORCE_DARK_ON
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                }

                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        Log.w("LoopinIG", "WebView console error (line ${consoleMessage.lineNumber()})")
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val target = request?.url?.toString() ?: return true
                                    val lower = target.lowercase()
                                    if (lower.startsWith("about:") || lower.startsWith("data:") || lower.startsWith("blob:")) {
                                        return false
                                    }
                                    // Safely extract fallback HTTPS URL from intent:// redirects so Instagram never blanks out
                                    if (lower.startsWith("intent://")) {
                                        val fallback = runCatching {
                                            Intent.parseUri(target, Intent.URI_INTENT_SCHEME)
                                                .getStringExtra("browser_fallback_url")
                                        }.getOrNull()
                                        if (isAllowedPersonalInstagramHost(fallback)) {
                                            view?.loadUrl(fallback!!)
                                        }
                                        return true
                                    }
                                    // Upgrade http:// Instagram redirects to https://
                                    val upgraded = upgradeInstagramHttpToHttps(target)
                                    if (upgraded != null) {
                                        view?.loadUrl(upgraded)
                                        return true
                                    }
                                    if (isAllowedPersonalInstagramHost(target)) {
                                        return false
                                    }
                                    // Route non-Instagram HTTPS links safely to the system browser
                                    if (lower.startsWith("https://")) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }
                                    }
                                    // Ignore instagram:// deep links so the in-app page stays open
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    isLoading = true
                                    pageError = null
                                }

                                override fun onPageCommitVisible(view: WebView?, url: String?) {
                                    hasCommittedVisible = true
                                    view?.evaluateJavascript(SAFE_DARK_MODE_JS, null)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    isLoading = false
                                    hasCommittedVisible = true
                                    view?.evaluateJavascript(SAFE_DARK_MODE_JS, null)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        val desc = error?.description?.toString()?.take(120)
                                        pageError = if (!desc.isNullOrBlank()) {
                                            "Couldn't load Instagram ($desc)."
                                        } else {
                                            "Couldn't connect to Instagram. Check your internet connection."
                                        }
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?,
                                ) {
                                    val code = errorResponse?.statusCode ?: return
                                    if (request?.isForMainFrame == true && code >= 400) {
                                        isLoading = false
                                        pageError = "Instagram returned an error (HTTP $code). Try reloading or open the Instagram app."
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?,
                                ) {
                                    handler?.cancel()
                                    isLoading = false
                                    pageError = "Secure connection to Instagram failed. Check device date/time or network."
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    Log.w("LoopinIG", "WebView render process gone (didCrash=${detail?.didCrash()})")
                                    webViewRef = null
                                    isLoading = false
                                    pageError = "Instagram viewer stopped unexpectedly. Tap Retry to reload."
                                    return true
                                }
                            }
                            loadUrl(initialUrlForInstance)
                            webViewRef = this
                        }
                    },
                )
            }

            // Visible loading indicator so the page never looks like a dead black screen
            if (isLoading && !hasCommittedVisible && pageError == null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    tonalElevation = 6.dp,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = "Loading Instagram…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Visible error fallback UI
            if (pageError != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "Instagram didn't load",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = pageError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = onOpenInstagramApp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ig_error_open_app_button"),
                            ) {
                                Text("Open IG", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    pageError = null
                                    isLoading = true
                                    hasCommittedVisible = false
                                    initialUrlForInstance = INSTAGRAM_HOME_URL
                                    webViewInstanceKey++
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ig_error_retry_button"),
                            ) {
                                Text("Retry", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Floating exit button when in Full Screen mode
            if (isFullScreen) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    IconButton(
                        onClick = { isFullScreen = false },
                        modifier = Modifier.testTag("ig_browser_exit_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = "Exit full screen",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Floating 1-tap Share to Loopin button
            ExtendedFloatingActionButton(
                onClick = {
                    val freshUrl = webViewRef?.url ?: currentUrl
                    val reel = InstagramReelClient.extractReelUrlFromSharedText(freshUrl)
                    if (reel != null) {
                        onShareReelUrl(reel.canonicalUrl)
                    } else {
                        onOpenManualShare()
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = if (detectedReel != null) "Share Reel" else "Share Link",
                        fontWeight = FontWeight.Bold,
                    )
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = if (detectedReel != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f)
                },
                contentColor = if (detectedReel != null) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
                    .testTag("ig_browser_share_reel_fab"),
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out of Instagram?") },
            text = {
                Text(
                    text = "This clears your personal Instagram cookies and login data stored on this device. Loopin never saves your password.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        webViewRef?.clearCache(true)
                        webViewRef?.clearHistory()
                        webViewRef?.loadUrl(INSTAGRAM_HOME_URL)
                    },
                    modifier = Modifier.testTag("confirm_ig_logout_button"),
                ) {
                    Text("Log out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
