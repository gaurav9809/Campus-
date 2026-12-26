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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.ThemePreferences
import com.example.data.InstagramReelClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URI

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
 * - Once signed in, prompts "Use this account" at the top to switch into Loopin's native
 *   Reels-Only player UI (hiding the browser bar and Instagram web chrome).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PersonalInstagramBrowser(
    onShareReelUrl: (String) -> Unit,
    onOpenManualShare: () -> Unit,
    onOpenInstagramApp: () -> Unit,
    onImmersiveModeChanged: (Boolean) -> Unit = {},
    onExitToCircleReels: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reelsOnlyPref by ThemePreferences.observeIgReelsOnlyMode(context).collectAsState(initial = null)
    val isReelsOnlyMode = reelsOnlyPref == true
    val latestReelsOnlyMode by rememberUpdatedState(isReelsOnlyMode)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    var initialUrlForInstance by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(INSTAGRAM_HOME_URL) }
    var isLoading by remember { mutableStateOf(true) }
    var hasCommittedVisible by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }
    var isSignedInDetected by remember { mutableStateOf(false) }
    var sessionExpired by remember { mutableStateOf(false) }
    var dismissedUseAccountPopup by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var loginCheckTrigger by remember { mutableIntStateOf(0) }

    val detectedReel = remember(currentUrl) {
        InstagramReelClient.extractReelUrlFromSharedText(currentUrl)
    }
    val latestShareAction = {
        val freshUrl = webViewRef?.url ?: currentUrl
        val reel = InstagramReelClient.extractReelUrlFromSharedText(freshUrl)
        if (reel != null) {
            onShareReelUrl(reel.canonicalUrl)
        } else {
            onOpenManualShare()
        }
    }

    // Initialize starting URL once DataStore preference resolves (prevents flash of browser bar)
    LaunchedEffect(reelsOnlyPref) {
        val resolved = reelsOnlyPref ?: return@LaunchedEffect
        if (initialUrlForInstance == null) {
            val startUrl = if (resolved) INSTAGRAM_REELS_URL else INSTAGRAM_HOME_URL
            initialUrlForInstance = startUrl
            currentUrl = startUrl
        }
    }

    LaunchedEffect(isFullScreen, isReelsOnlyMode) {
        onImmersiveModeChanged(isFullScreen || isReelsOnlyMode)
    }

    DisposableEffect(Unit) {
        onDispose {
            onImmersiveModeChanged(false)
        }
    }

    // Debounced read-only DOM login check after page load or auth route transitions
    LaunchedEffect(loginCheckTrigger, webViewRef, isReelsOnlyMode) {
        val wv = webViewRef ?: return@LaunchedEffect
        val liveUrl = wv.url ?: currentUrl
        // Skip DOM polling while smoothly swiping between Reels when already signed in
        if (isReelsOnlyMode && isSignedInDetected && !isInstagramLoginOrAuthUrl(liveUrl)) {
            return@LaunchedEffect
        }
        delay(800)
        wv.evaluateJavascript(LOGIN_STATE_CHECK_JS) { raw ->
            val cleaned = raw?.trim()?.trim('"').orEmpty()
            when (cleaned) {
                "logged_in" -> {
                    isSignedInDetected = true
                    sessionExpired = false
                }
                "logged_out" -> {
                    isSignedInDetected = false
                    if (isReelsOnlyMode) {
                        sessionExpired = true
                    }
                }
                else -> {
                    val freshUrl = wv.url ?: currentUrl
                    if (isInstagramLoginOrAuthUrl(freshUrl)) {
                        isSignedInDetected = false
                        if (isReelsOnlyMode) sessionExpired = true
                    }
                }
            }
        }
    }

    // Keep CSS cleaner synced when toggling between Reels-only and full web
    LaunchedEffect(isReelsOnlyMode, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isReelsOnlyMode) {
            wv.evaluateJavascript(REELS_ONLY_CLEAN_JS, null)
        } else {
            wv.evaluateJavascript(REMOVE_REELS_ONLY_CLEAN_JS, null)
            sessionExpired = false
        }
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

    fun activateReelsOnlyMode() {
        dismissedUseAccountPopup = true
        sessionExpired = false
        scope.launch {
            ThemePreferences.saveIgReelsOnlyMode(context, true)
        }
        val liveUrl = webViewRef?.url ?: currentUrl
        if (!isReelsOnlyAllowedPath(liveUrl) || isInstagramLoginOrAuthUrl(liveUrl)) {
            navigateTo(INSTAGRAM_REELS_URL)
        } else {
            webViewRef?.evaluateJavascript(REELS_ONLY_CLEAN_JS, null)
        }
    }

    fun exitToFullWebMode() {
        isFullScreen = false
        dismissedUseAccountPopup = true
        sessionExpired = false
        scope.launch {
            ThemePreferences.saveIgReelsOnlyMode(context, false)
        }
        webViewRef?.evaluateJavascript(REMOVE_REELS_ONLY_CLEAN_JS, null)
    }

    BackHandler(enabled = isFullScreen || isReelsOnlyMode || canGoBack) {
        when {
            isFullScreen -> isFullScreen = false
            isReelsOnlyMode -> onExitToCircleReels()
            else -> webViewRef?.goBack()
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
        // Slim OLED black private browser toolbar (ONLY shown before activating Reels-Only mode)
        if (!isReelsOnlyMode && !isFullScreen) {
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
            val startUrlReady = initialUrlForInstance
            if (startUrlReady != null) {
                key(webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                // Use LAYER_TYPE_NONE so Chromium renders directly via hardware compositor
                                // without an extra offscreen FBO copy on every video frame.
                                setLayerType(View.LAYER_TYPE_NONE, null)
                                overScrollMode = View.OVER_SCROLL_NEVER
                                isVerticalScrollBarEnabled = false
                                isHorizontalScrollBarEnabled = false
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
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        offscreenPreRaster = true
                                    }
                                    userAgentString = buildMobileChromeUserAgent(userAgentString)
                                    // Native dark mode is handled via color-scheme: dark (avoid FORCE_DARK_ON per-frame shader lag).
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        if (newProgress == 100 || kotlin.math.abs(newProgress - loadProgress) >= 10) {
                                            loadProgress = newProgress
                                        }
                                        val nextLoading = newProgress < 100 && (!hasCommittedVisible || newProgress < 85)
                                        if (isLoading != nextLoading) {
                                            isLoading = nextLoading
                                        }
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
                                                view?.loadUrl(
                                                    if (latestReelsOnlyMode && !isReelsOnlyAllowedPath(fallback)) INSTAGRAM_REELS_URL
                                                    else fallback!!
                                                )
                                            }
                                            return true
                                        }
                                        // Upgrade http:// Instagram redirects to https://
                                        val upgraded = upgradeInstagramHttpToHttps(target)
                                        if (upgraded != null) {
                                            view?.loadUrl(
                                                if (latestReelsOnlyMode && !isReelsOnlyAllowedPath(upgraded)) INSTAGRAM_REELS_URL
                                                else upgraded
                                            )
                                            return true
                                        }
                                        if (isAllowedPersonalInstagramHost(target)) {
                                            // Keep navigation strictly inside Reels while in Reels-Only mode
                                            if (latestReelsOnlyMode && !isReelsOnlyAllowedPath(target)) {
                                                return true
                                            }
                                            return false
                                        }
                                        // In Reels-Only mode, block wandering off to external browsers silently
                                        if (latestReelsOnlyMode) {
                                            return true
                                        }
                                        // Route non-Instagram HTTPS links safely to the system browser in full web mode
                                        if (lower.startsWith("https://")) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        }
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
                                        view?.evaluateJavascript(
                                            if (latestReelsOnlyMode) REELS_ONLY_CLEAN_JS else SAFE_DARK_MODE_JS,
                                            null,
                                        )
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                            // If React SPA routes off Reels while in Reels-Only mode, pull back gently
                                            if (latestReelsOnlyMode && !isReelsOnlyAllowedPath(url)) {
                                                view?.loadUrl(INSTAGRAM_REELS_URL)
                                                return
                                            }
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        loginCheckTrigger++
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        isLoading = false
                                        hasCommittedVisible = true
                                        view?.evaluateJavascript(
                                            if (latestReelsOnlyMode) REELS_ONLY_CLEAN_JS else SAFE_DARK_MODE_JS,
                                            null,
                                        )
                                        loginCheckTrigger++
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
                                loadUrl(startUrlReady)
                                webViewRef = this
                            }
                        },
                    )
                }
            }

            // Thin loading bar at top in Reels-Only mode (since browser toolbar is hidden)
            if (isReelsOnlyMode && !isFullScreen && isLoading && pageError == null) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter),
                )
            }

            // Animated top popup: "Use this account" -> removes web bar & launches native Only Reels UI
            UseThisAccountPopup(
                visible = !isReelsOnlyMode && !isFullScreen && isSignedInDetected && !dismissedUseAccountPopup && pageError == null,
                onUseAccount = { activateReelsOnlyMode() },
                onDismiss = { dismissedUseAccountPopup = true },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Native Loopin Reels-Only UI overlays
            if (isReelsOnlyMode && !isFullScreen && pageError == null) {
                ReelsOnlyTopOverlay(
                    sessionExpired = sessionExpired,
                    isMuted = isMuted,
                    onToggleMute = {
                        val nextMuted = !isMuted
                        isMuted = nextMuted
                        webViewRef?.evaluateJavascript(buildToggleMuteJs(nextMuted), null)
                    },
                    onEnterFullScreen = { isFullScreen = true },
                    onSignInAgain = {
                        exitToFullWebMode()
                        navigateTo(INSTAGRAM_HOME_URL)
                    },
                    onReload = {
                        pageError = null
                        isLoading = true
                        webViewRef?.loadUrl(INSTAGRAM_REELS_URL)
                    },
                    onOpenFullWeb = {
                        exitToFullWebMode()
                    },
                    onOpenInstagramApp = onOpenInstagramApp,
                    onLogout = { showLogoutDialog = true },
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                ReelsOnlyActionRail(
                    hasDetectedReel = detectedReel != null,
                    onShareReel = latestShareAction,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )

                // Subtle bottom frosted app-UI label
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                            )
                        )
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 14.dp, end = 72.dp, bottom = 14.dp, top = 20.dp)
                        .align(Alignment.BottomStart),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = Color.Black.copy(alpha = 0.52f),
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50.dp),
                        ),
                    ) {
                        Text(
                            text = if (detectedReel != null) "Reel ready · Tap share" else "Only Reels · Your Instagram",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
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
                            text = if (isReelsOnlyMode) "Loading your Reels…" else "Loading Instagram…",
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
                                    initialUrlForInstance = if (isReelsOnlyMode) INSTAGRAM_REELS_URL else INSTAGRAM_HOME_URL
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
                        .windowInsetsPadding(WindowInsets.statusBars)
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

            // Floating 1-tap Share FAB (only in full web mode; Reels-Only mode uses the native right-side action rail)
            if (!isReelsOnlyMode) {
                ExtendedFloatingActionButton(
                    onClick = latestShareAction,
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
                        isSignedInDetected = false
                        dismissedUseAccountPopup = false
                        sessionExpired = false
                        scope.launch {
                            ThemePreferences.saveIgReelsOnlyMode(context, false)
                        }
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        webViewRef?.clearCache(true)
                        webViewRef?.clearHistory()
                        webViewRef?.evaluateJavascript(REMOVE_REELS_ONLY_CLEAN_JS, null)
                        navigateTo(INSTAGRAM_HOME_URL)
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
