package com.example.ui

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.core.findActivity
import com.example.data.InstagramReelClient
import com.example.data.SharedReel

/**
 * Styles Instagram's /embed/ Reel cleanly on a pure black background while keeping
 * Instagram's native Like, Comment, and Share options visible and autoplaying the video.
 */
internal const val FULLSCREEN_EMBED_REEL_JS =
    "(function(){try{" +
        "var de=document.documentElement;" +
        "if(de&&de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-embed-full-style';" +
        "var s=document.getElementById(id);" +
        "if(!s){s=document.createElement('style');s.id=id;(document.head||de).appendChild(s);}" +
        "s.textContent='" +
        "html,body{margin:0!important;padding:0!important;width:100%!important;min-height:100vh!important;background:#000!important;}" +
        "body{display:flex!important;align-items:center!important;justify-content:center!important;}" +
        ".Embed,.EmbedFrame{background:#000!important;border:0!important;box-shadow:none!important;width:100%!important;max-width:100vw!important;margin:0 auto!important;}" +
        "';" +
        "var tryPlayVideo=function(v){" +
        "if(!v||v.dataset.loopinUserPaused==='1')return;" +
        "var p=v.play();" +
        "if(p&&p.catch){p.catch(function(){" +
        "if(!v.muted){v.muted=true;var pm=v.play();if(pm&&pm.catch)pm.catch(function(){});}" +
        "});}" +
        "};" +
        "var alignNow=function(){" +
        "var vs=document.querySelectorAll('video');" +
        "if(vs.length===0){" +
        "var plays=document.querySelectorAll('a.EmbedVideoPlayButton,.EmbedVideoPlayButton,[aria-label*=\"Play\" i],.PlaySprite,.SpritePlay');" +
        "for(var j=0;j<plays.length;j++){" +
        "var pb=plays[j];" +
        "if(!pb.dataset.loopinTriggered){pb.dataset.loopinTriggered='1';try{pb.click();}catch(err){}}" +
        "}" +
        "}" +
        "for(var i=0;i<vs.length;i++){" +
        "var v=vs[i];" +
        "v.playsInline=true;v.loop=true;" +
        "if(!v.dataset.loopinBound){" +
        "v.dataset.loopinBound='1';" +
        "v.addEventListener('loadedmetadata',function(){tryPlayVideo(this);});" +
        "v.addEventListener('canplay',function(){tryPlayVideo(this);});" +
        "}" +
        "if(v.paused){tryPlayVideo(v);}" +
        "}" +
        "};" +
        "alignNow();" +
        "setTimeout(alignNow,350);" +
        "setTimeout(alignNow,1000);" +
        "setTimeout(alignNow,2200);" +
        "if(!window.__loopinObserver&&document.body&&window.MutationObserver){" +
        "var t=null;" +
        "window.__loopinObserver=new MutationObserver(function(){" +
        "if(t)return;t=setTimeout(function(){t=null;alignNow();},200);" +
        "});" +
        "window.__loopinObserver.observe(document.body,{childList:true,subtree:true});" +
        "}" +
        "}catch(e){}})()"

/**
 * Cleans Instagram's canonical mobile Reel page (/reel/<shortcode>/) when /embed/ blocks playback:
 * keeps Instagram's Like, Comment, and Share controls intact while hiding top/bottom site nav bars
 * and autoplaying the Reel on a dark background.
 */
internal const val FULLSCREEN_CANONICAL_REEL_JS =
    "(function(){try{" +
        "var de=document.documentElement;" +
        "if(de&&de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-canonical-reel-style';" +
        "var s=document.getElementById(id);" +
        "if(!s){s=document.createElement('style');s.id=id;(document.head||de).appendChild(s);}" +
        "s.textContent='" +
        "html,body{margin:0!important;padding:0!important;background:#000!important;}" +
        "header[role=\"banner\"],nav[role=\"navigation\"],div[role=\"tablist\"]," +
        "a[href*=\"play.google.com\"],a[href*=\"itunes.apple.com\"],a[href*=\"onelink.me\"]{display:none!important;}" +
        "';" +
        "var cleanDom=function(){" +
        "var vids=document.querySelectorAll('video');" +
        "if(vids.length>0){" +
        "var dismissers=document.querySelectorAll('[role=\"dialog\"] button[aria-label=\"Close\"],[role=\"dialog\"] [aria-label=\"Close\"],[role=\"dialog\"] button,[role=\"dialog\"] [role=\"button\"]');" +
        "for(var d=0;d<dismissers.length;d++){" +
        "var b=dismissers[d];" +
        "var bt=(b.getAttribute('aria-label')||b.textContent||'').trim();" +
        "if(/^(close|not now|dismiss)$/i.test(bt)&&!b.dataset.loopinClosed){b.dataset.loopinClosed='1';try{b.click();}catch(e){}}" +
        "}" +
        "}" +
        "for(var j=0;j<vids.length;j++){" +
        "var v=vids[j];" +
        "v.playsInline=true;v.loop=true;" +
        "if(!v.dataset.loopinBound){" +
        "v.dataset.loopinBound='1';" +
        "var playSafe=function(vid){" +
        "if(vid.dataset.loopinUserPaused==='1')return;" +
        "var p=vid.play();" +
        "if(p&&p.catch){p.catch(function(){if(!vid.muted){vid.muted=true;var pm=vid.play();if(pm&&pm.catch)pm.catch(function(){});}});}" +
        "};" +
        "v.addEventListener('loadedmetadata',function(){playSafe(this);});" +
        "v.addEventListener('canplay',function(){playSafe(this);});" +
        "}" +
        "if(v.paused&&v.dataset.loopinUserPaused!=='1'){" +
        "var pr=v.play();if(pr&&pr.catch){pr.catch(function(){if(!v.muted){v.muted=true;var pm=v.play();if(pm&&pm.catch)pm.catch(function(){});}});}" +
        "}" +
        "}" +
        "};" +
        "cleanDom();" +
        "setTimeout(cleanDom,400);" +
        "setTimeout(cleanDom,1200);" +
        "setTimeout(cleanDom,2500);" +
        "if(!window.__loopinCanonObs&&document.body&&window.MutationObserver){" +
        "var t=null;" +
        "window.__loopinCanonObs=new MutationObserver(function(){" +
        "if(t)return;t=setTimeout(function(){t=null;cleanDom();},220);" +
        "});" +
        "window.__loopinCanonObs.observe(document.body,{childList:true,subtree:true});" +
        "}" +
        "}catch(e){}})()"

/**
 * Sets FLAG_SECURE on the hosting Activity (and Dialog window if inside one) while composed,
 * blocking screenshots and screen recording while viewing private circle reels.
 */
@Composable
fun ReelWindowProtectionEffect() {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(context, view) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val activityWindow = context.findActivity()?.window
        val hadDialogFlag = dialogWindow?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
        val hadActivityFlag = activityWindow?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0

        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        onDispose {
            if (!hadDialogFlag) dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (!hadActivityFlag) activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * Reusable hardened view-only Instagram Reel WebView:
 * - Opens directly on Instagram's mobile web Reel page (with Like, Comment, Share, and autoplay)
 *   so Reels play automatically on the web while keeping navigation locked to Reels.
 * - Falls back to /embed/ automatically if web redirects to login for an unauthenticated viewer.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ViewOnlyReelWebView(
    reelUrl: String,
    modifier: Modifier = Modifier,
    onOpenMyInstagram: (() -> Unit)? = null,
    onOpenFallback: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val parsed = remember(reelUrl) { InstagramReelClient.parseAndValidateReelUrl(reelUrl) }
    val embedUrl = remember(parsed) {
        parsed?.let { InstagramReelClient.buildSafeEmbedUrl(it) }
    }
    val canonicalUrl = remember(parsed) { parsed?.canonicalUrl }
    var useCanonicalFallback by remember(reelUrl) {
        mutableStateOf(true)
    }
    var triedEmbedAfterLogin by remember(reelUrl) {
        mutableStateOf(false)
    }
    val activeLoadUrl = if (useCanonicalFallback) canonicalUrl else embedUrl

    var isPageLoading by remember(activeLoadUrl) { mutableStateOf(true) }
    var hasCommittedVisible by remember(activeLoadUrl) { mutableStateOf(false) }
    var pageError by remember(activeLoadUrl) { mutableStateOf<String?>(null) }
    var embedVideoMissing by remember(activeLoadUrl) { mutableStateOf(false) }
    var needsInstagramSignIn by remember(activeLoadUrl) { mutableStateOf(false) }
    var reloadKey by remember(reelUrl) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Probe after load: ensure video plays; if canonical web hits a login gate for an
    // unauthenticated user, try /embed/ automatically; otherwise show helpful actions.
    androidx.compose.runtime.LaunchedEffect(activeLoadUrl, reloadKey, isPageLoading, useCanonicalFallback) {
        if (isPageLoading || pageError != null) return@LaunchedEffect
        val waitMs = if (useCanonicalFallback) 3200L else 2200L
        kotlinx.coroutines.delay(waitMs)
        val wv = webViewRef ?: return@LaunchedEffect
        wv.evaluateJavascript(
            "(function(){try{" +
                "var pw=!!document.querySelector('input[type=\"password\"],form#loginForm');" +
                "if(pw)return 'login';" +
                "var vs=document.querySelectorAll('video');" +
                "for(var i=0;i<vs.length;i++){var v=vs[i];if(v.readyState>=1||!!v.currentSrc||!!v.src)return 'ok';}" +
                "return vs.length>0?'empty':'none';" +
                "}catch(e){return 'none';}})()"
        ) { raw ->
            val state = raw?.trim()?.trim('"').orEmpty()
            if (state != "ok") {
                if (state == "login" && useCanonicalFallback && !triedEmbedAfterLogin && parsed?.kind != "share" && embedUrl != null) {
                    triedEmbedAfterLogin = true
                    useCanonicalFallback = false
                } else if (!useCanonicalFallback && canonicalUrl != null && !triedEmbedAfterLogin) {
                    useCanonicalFallback = true
                } else {
                    wv.evaluateJavascript(
                        if (useCanonicalFallback) FULLSCREEN_CANONICAL_REEL_JS else FULLSCREEN_EMBED_REEL_JS,
                        null,
                    )
                    if (state == "login") {
                        needsInstagramSignIn = true
                    }
                    embedVideoMissing = true
                }
            }
        }
    }

    if (activeLoadUrl == null) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Invalid Instagram Reel link.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    Box(modifier = modifier.background(Color.Black)) {
        key(activeLoadUrl, reloadKey) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val blankPoster = android.graphics.Bitmap.createBitmap(
                        1,
                        1,
                        android.graphics.Bitmap.Config.ARGB_8888,
                    ).apply { eraseColor(android.graphics.Color.BLACK) }

                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setLayerType(View.LAYER_TYPE_NONE, null)
                        overScrollMode = View.OVER_SCROLL_NEVER
                        setBackgroundColor(android.graphics.Color.BLACK)
                        isLongClickable = false
                        isHapticFeedbackEnabled = false
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        setOnLongClickListener { true }
                        setDownloadListener { _, _, _, _, _ ->
                            // View-only mode: downloads are intentionally disabled.
                        }
                        settings.apply {
                            javaScriptEnabled = true // Needed for Instagram's Reel player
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
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): android.graphics.Bitmap = blankPoster
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url?.toString() ?: return true
                                val lower = target.lowercase()
                                if (request.isForMainFrame == false &&
                                    (lower.startsWith("about:") || lower.startsWith("blob:") || lower.startsWith("data:"))
                                ) {
                                    return false
                                }
                                if (lower.startsWith("intent://")) {
                                    val fallback = runCatching {
                                        android.content.Intent.parseUri(target, android.content.Intent.URI_INTENT_SCHEME)
                                            .getStringExtra("browser_fallback_url")
                                    }.getOrNull()
                                    if (!fallback.isNullOrBlank() && InstagramReelClient.isAllowedWebViewUrl(fallback)) {
                                        view?.loadUrl(fallback)
                                    }
                                    return true
                                }
                                if (lower.startsWith("http://")) {
                                    val upgraded = "https://" + target.substring(7)
                                    if (InstagramReelClient.isAllowedWebViewUrl(upgraded)) {
                                        view?.loadUrl(upgraded)
                                    }
                                    return true
                                }
                                if (!InstagramReelClient.isAllowedWebViewUrl(target)) return true
                                if (lower.contains("dl=1")) return true
                                if (lower.contains("/accounts/login") || lower.contains("/accounts/onetap")) {
                                    if (useCanonicalFallback && !triedEmbedAfterLogin && parsed?.kind != "share" && embedUrl != null) {
                                        triedEmbedAfterLogin = true
                                        useCanonicalFallback = false
                                    } else {
                                        isPageLoading = false
                                        needsInstagramSignIn = true
                                        pageError = "Instagram asked for sign-in to watch this Reel. Sign in once under My Instagram or tap Open IG."
                                    }
                                    return true
                                }
                                if (request.isForMainFrame) {
                                    if (!useCanonicalFallback && !lower.contains("/embed")) {
                                        useCanonicalFallback = true
                                        return true
                                    }
                                    if (useCanonicalFallback) {
                                        val isReelPath = lower.contains("/reel/") ||
                                            lower.contains("/reels/") ||
                                            lower.contains("/p/") ||
                                            lower.contains("/tv/") ||
                                            lower.contains("/share/")
                                        if (!isReelPath) return true
                                    }
                                }
                                return false
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                hasCommittedVisible = true
                                view?.evaluateJavascript(
                                    if (useCanonicalFallback) FULLSCREEN_CANONICAL_REEL_JS else FULLSCREEN_EMBED_REEL_JS,
                                    null,
                                )
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isPageLoading = false
                                hasCommittedVisible = true
                                view?.evaluateJavascript(
                                    if (useCanonicalFallback) FULLSCREEN_CANONICAL_REEL_JS else FULLSCREEN_EMBED_REEL_JS,
                                    null,
                                )
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    if (useCanonicalFallback && !triedEmbedAfterLogin && parsed?.kind != "share" && embedUrl != null) {
                                        triedEmbedAfterLogin = true
                                        useCanonicalFallback = false
                                    } else {
                                        isPageLoading = false
                                        pageError = "Couldn't load this Reel. Check your connection and retry."
                                    }
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: android.webkit.WebResourceResponse?,
                            ) {
                                val code = errorResponse?.statusCode ?: return
                                if (request?.isForMainFrame == true && code >= 400) {
                                    if (useCanonicalFallback && !triedEmbedAfterLogin && parsed?.kind != "share" && embedUrl != null) {
                                        triedEmbedAfterLogin = true
                                        useCanonicalFallback = false
                                    } else {
                                        isPageLoading = false
                                        pageError = "This Reel is unavailable right now (HTTP $code)."
                                    }
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                webViewRef = null
                                isPageLoading = false
                                pageError = "Reel player restarted. Tap Retry to play again."
                                return true
                            }
                        }
                        loadUrl(activeLoadUrl)
                        webViewRef = this
                    }
                },
                onRelease = { wv ->
                    wv.stopLoading()
                    wv.destroy()
                    if (webViewRef === wv) {
                        webViewRef = null
                    }
                },
            )
        }

        if (isPageLoading && pageError == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
            )
            if (!hasCommittedVisible) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Loading Reel…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (embedVideoMissing && pageError == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, bottom = 28.dp, end = 88.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (needsInstagramSignIn) "Sign in needed?" else "Reel not playing?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (needsInstagramSignIn && onOpenMyInstagram != null) {
                        androidx.compose.material3.TextButton(
                            onClick = onOpenMyInstagram,
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("My IG", fontWeight = FontWeight.Bold)
                        }
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            embedVideoMissing = false
                            needsInstagramSignIn = false
                            pageError = null
                            isPageLoading = true
                            hasCommittedVisible = false
                            reloadKey++
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            if (onOpenFallback != null) {
                                onOpenFallback()
                            } else {
                                val target = parsed?.canonicalUrl ?: reelUrl
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(target),
                                ).apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Open IG", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (pageError != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = pageError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (needsInstagramSignIn && onOpenMyInstagram != null) {
                            Button(
                                onClick = onOpenMyInstagram,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("My Instagram", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    embedVideoMissing = false
                                    needsInstagramSignIn = false
                                    pageError = null
                                    isPageLoading = true
                                    hasCommittedVisible = false
                                    reloadKey++
                                },
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                val target = parsed?.canonicalUrl ?: reelUrl
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(target),
                                ).apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Open IG", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen view-only Reel dialog (used when tapping a Reel link inside encrypted group chat).
 */
@Composable
fun ReelPlayerDialog(
    reel: SharedReel,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ReelWindowProtectionEffect()

        Surface(
            color = Color.Black,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ViewOnlyReelWebView(
                    reelUrl = reel.reelUrl,
                    modifier = Modifier.fillMaxSize(),
                )

                // Overlaid top bar with soft dark scrim
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_reel_player_button"),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close reel player",
                                tint = Color.White,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = reel.title.ifBlank { "Instagram Reel" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "View-only · No downloads",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                }

                if (!reel.captionNote.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(16.dp)
                            .align(Alignment.BottomCenter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Text(
                            text = "${reel.sharedByName}:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = reel.captionNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
