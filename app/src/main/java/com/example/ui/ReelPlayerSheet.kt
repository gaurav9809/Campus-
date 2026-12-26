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
 * Makes Instagram's /embed/ Reel fill the entire Circle Reels viewport edge-to-edge on pure black,
 * hiding Instagram Like/Comment/Share/caption chrome without hiding .EmbeddedMedia containers or
 * breaking lazy <video> hydration.
 */
internal const val FULLSCREEN_EMBED_REEL_JS =
    "(function(){try{" +
        "var de=document.documentElement;" +
        "if(de&&de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-embed-full-style';" +
        "var s=document.getElementById(id);" +
        "if(!s){s=document.createElement('style');s.id=id;(document.head||de).appendChild(s);}" +
        "s.textContent='" +
        "html,body{margin:0!important;padding:0!important;width:100vw!important;height:100vh!important;overflow:hidden!important;background:#000!important;}" +
        ".Header,.Footer,.HoverCard,.Caption,.CaptionUsername,.CaptionComments,.SocialProof,.Feedback," +
        ".PrimaryCTA,.SecondaryCTA,.WatchOnInstagram,.ViewMoreOnInstagram,.EmbedSidecar>.SidecarPagination," +
        "header,footer,nav,[role=\"banner\"],[data-testid=\"post-comment-root\"]{display:none!important;}" +
        ".Embed,.EmbedFrame,.EmbedMedia,.EmbeddedMedia,.EmbeddedMediaFrame,.EmbedVideoWrapper{" +
        "background:#000!important;border:0!important;box-shadow:none!important;margin:0!important;padding:0!important;" +
        "width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;display:block!important;}" +
        "iframe{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;border:0!important;background:#000!important;}" +
        "img.EmbeddedMediaImage{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;" +
        "max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;" +
        "object-fit:contain!important;object-position:center center!important;background:#000!important;z-index:2147483640!important;}" +
        "video{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;" +
        "max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;" +
        "object-fit:contain!important;object-position:center center!important;background:#000!important;" +
        "z-index:2147483647!important;display:block!important;visibility:visible!important;opacity:1!important;pointer-events:auto!important;}" +
        "';" +
        "var chromeRe=/^(like|unlike|comment|share|send|save|more options|watch on instagram|view more on instagram|view profile|log in|sign up|open instagram|open app|audio|mute|unmute)$/i;" +
        "var scrubChrome=function(){" +
        "var els=document.querySelectorAll('a,button,[role=\"button\"]');" +
        "for(var i=0;i<els.length;i++){" +
        "var el=els[i];" +
        "if(el.classList.contains('EmbeddedMedia')||el.classList.contains('EmbedMedia')||el.classList.contains('EmbedVideoPlayButton'))continue;" +
        "if(el.querySelector('video,img,.EmbeddedMediaImage,.EmbedVideoPlayButton,.PlaySprite,.SpritePlay'))continue;" +
        "var lbl=(el.getAttribute('aria-label')||el.textContent||'').trim();" +
        "if(/play/i.test(lbl))continue;" +
        "if(chromeRe.test(lbl)){el.style.setProperty('display','none','important');}" +
        "}" +
        "};" +
        "var hidePosterIfReady=function(v){" +
        "if(!v)return;" +
        "if(v.readyState>=2||!v.paused||v.currentTime>0){" +
        "var imgs=document.querySelectorAll('img.EmbeddedMediaImage,.EmbedVideoPlayButton,.PlaySprite,.SpritePlay');" +
        "for(var k=0;k<imgs.length;k++){imgs[k].style.setProperty('display','none','important');}" +
        "}" +
        "};" +
        "var tryPlayVideo=function(v){" +
        "if(!v||v.dataset.loopinUserPaused==='1')return;" +
        "var p=v.play();" +
        "if(p&&p.catch){p.catch(function(){" +
        "if(!v.muted){v.muted=true;var pm=v.play();if(pm&&pm.catch)pm.catch(function(){});}" +
        "});}" +
        "};" +
        "var alignNow=function(){" +
        "window.scrollTo(0,0);" +
        "scrubChrome();" +
        "var vs=document.querySelectorAll('video');" +
        "if(vs.length===0){" +
        "var plays=document.querySelectorAll('a.EmbedVideoPlayButton,.EmbedVideoPlayButton,[aria-label*=\"Play\" i],.PlaySprite,.SpritePlay,a.EmbeddedMedia');" +
        "for(var j=0;j<plays.length;j++){" +
        "var pb=plays[j];" +
        "if(pb.tagName==='A'&&pb.classList.contains('EmbeddedMedia')&&!pb.dataset.loopinClickBound){" +
        "pb.dataset.loopinClickBound='1';" +
        "pb.addEventListener('click',function(ev){ev.preventDefault();});" +
        "}" +
        "if(!pb.dataset.loopinTriggered){pb.dataset.loopinTriggered='1';try{pb.click();}catch(err){}}" +
        "}" +
        "}" +
        "for(var i=0;i<vs.length;i++){" +
        "var v=vs[i];" +
        "v.playsInline=true;v.loop=true;v.controls=false;" +
        "if(!v.dataset.loopinBound){" +
        "v.dataset.loopinBound='1';" +
        "v.addEventListener('playing',function(){hidePosterIfReady(this);});" +
        "v.addEventListener('timeupdate',function(){hidePosterIfReady(this);});" +
        "v.addEventListener('loadedmetadata',function(){tryPlayVideo(this);});" +
        "v.addEventListener('loadeddata',function(){hidePosterIfReady(this);tryPlayVideo(this);});" +
        "v.addEventListener('canplay',function(){hidePosterIfReady(this);tryPlayVideo(this);});" +
        "v.addEventListener('click',function(ev){" +
        "ev.stopPropagation();" +
        "if(this.muted){this.muted=false;}" +
        "if(this.paused){this.dataset.loopinUserPaused='';tryPlayVideo(this);}" +
        "else{this.dataset.loopinUserPaused='1';this.pause();}" +
        "});" +
        "}" +
        "hidePosterIfReady(v);" +
        "if(v.paused){tryPlayVideo(v);}" +
        "}" +
        "};" +
        "alignNow();" +
        "setTimeout(alignNow,350);" +
        "setTimeout(alignNow,1000);" +
        "setTimeout(alignNow,2200);" +
        "setTimeout(alignNow,4000);" +
        "if(!window.__loopinObserver&&document.body&&window.MutationObserver){" +
        "var t=null;" +
        "window.__loopinObserver=new MutationObserver(function(){" +
        "if(t)return;t=setTimeout(function(){t=null;alignNow();},180);" +
        "});" +
        "window.__loopinObserver.observe(document.body,{childList:true,subtree:true});" +
        "}" +
        "if(!window.__loopinAlignBound){window.__loopinAlignBound=true;window.addEventListener('resize',alignNow,{passive:true});}" +
        "}catch(e){}})()"

/**
 * Cleans Instagram's canonical mobile Reel page (/reel/<shortcode>/) when /embed/ blocks playback:
 * strips navigation chrome, Instagram Like/Comment/Share buttons, and upsell banners while keeping
 * the <video> fullscreen and autoplaying inside Circle Reels.
 */
internal const val FULLSCREEN_CANONICAL_REEL_JS =
    "(function(){try{" +
        "var de=document.documentElement;" +
        "if(de&&de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-canonical-reel-style';" +
        "var s=document.getElementById(id);" +
        "if(!s){s=document.createElement('style');s.id=id;(document.head||de).appendChild(s);}" +
        "s.textContent='" +
        "html,body{margin:0!important;padding:0!important;width:100vw!important;height:100vh!important;overflow:hidden!important;background:#000!important;}" +
        "header[role=\"banner\"],nav[role=\"navigation\"],div[role=\"tablist\"]," +
        "a[href*=\"play.google.com\"],a[href*=\"itunes.apple.com\"],a[href*=\"onelink.me\"]{display:none!important;}" +
        "video{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;" +
        "max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;" +
        "object-fit:contain!important;object-position:center center!important;background:#000!important;" +
        "z-index:2147483640!important;display:block!important;visibility:visible!important;opacity:1!important;pointer-events:auto!important;}" +
        "';" +
        "var actionRe=/^(like|unlike|comment|share|send|save|more|more options|open app|use the instagram app|get the app|audio is muted|toggle audio)$/i;" +
        "var cleanDom=function(){" +
        "var vids=document.querySelectorAll('video');" +
        "var hasVid=vids.length>0;" +
        "if(hasVid){" +
        "var dismissers=document.querySelectorAll('[role=\"dialog\"] button[aria-label=\"Close\"],[role=\"dialog\"] [aria-label=\"Close\"],[role=\"dialog\"] button,[role=\"dialog\"] [role=\"button\"]');" +
        "for(var d=0;d<dismissers.length;d++){" +
        "var b=dismissers[d];" +
        "var bt=(b.getAttribute('aria-label')||b.textContent||'').trim();" +
        "if(/^(close|not now|dismiss)$/i.test(bt)&&!b.dataset.loopinClosed){b.dataset.loopinClosed='1';try{b.click();}catch(e){}}" +
        "}" +
        "}" +
        "var btns=document.querySelectorAll('button,[role=\"button\"],a,svg[aria-label]');" +
        "for(var i=0;i<btns.length;i++){" +
        "var el=btns[i];" +
        "if(el.querySelector('video'))continue;" +
        "var lbl=(el.getAttribute('aria-label')||el.textContent||'').trim();" +
        "if(actionRe.test(lbl)){" +
        "var target=el.closest('button,[role=\"button\"],a')||el;" +
        "if(target&&!target.querySelector('video')){target.style.setProperty('display','none','important');}" +
        "}" +
        "}" +
        "for(var j=0;j<vids.length;j++){" +
        "var v=vids[j];" +
        "v.playsInline=true;v.loop=true;v.controls=false;" +
        "if(!v.dataset.loopinBound){" +
        "v.dataset.loopinBound='1';" +
        "var playSafe=function(vid){" +
        "if(vid.dataset.loopinUserPaused==='1')return;" +
        "var p=vid.play();" +
        "if(p&&p.catch){p.catch(function(){if(!vid.muted){vid.muted=true;var pm=vid.play();if(pm&&pm.catch)pm.catch(function(){});}});}" +
        "};" +
        "v.addEventListener('loadedmetadata',function(){playSafe(this);});" +
        "v.addEventListener('canplay',function(){playSafe(this);});" +
        "v.addEventListener('click',function(ev){" +
        "ev.stopPropagation();" +
        "if(this.muted){this.muted=false;}" +
        "if(this.paused){this.dataset.loopinUserPaused='';playSafe(this);}" +
        "else{this.dataset.loopinUserPaused='1';this.pause();}" +
        "});" +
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
 * - Tries /embed/ first, and automatically switches in-place to the canonical mobile Reel page
 *   if /embed/ redirects, errors, or serves a static "Watch on Instagram" card without <video>.
 * - Strictly restricted to HTTPS Instagram/CDN hosts with downloads and long-press save blocked.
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
        mutableStateOf(parsed?.kind == "share")
    }
    val activeLoadUrl = if (useCanonicalFallback) canonicalUrl else embedUrl

    var isPageLoading by remember(activeLoadUrl) { mutableStateOf(true) }
    var hasCommittedVisible by remember(activeLoadUrl) { mutableStateOf(false) }
    var pageError by remember(activeLoadUrl) { mutableStateOf<String?>(null) }
    var embedVideoMissing by remember(activeLoadUrl) { mutableStateOf(false) }
    var needsInstagramSignIn by remember(activeLoadUrl) { mutableStateOf(false) }
    var reloadKey by remember(reelUrl) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Probe after load: if /embed/ didn't hydrate a real <video>, auto-switch to canonical page;
    // if canonical page still lacks <video>, surface helpful fallback / My Instagram sign-in prompt.
    androidx.compose.runtime.LaunchedEffect(activeLoadUrl, reloadKey, isPageLoading, useCanonicalFallback) {
        if (isPageLoading || pageError != null) return@LaunchedEffect
        val waitMs = if (useCanonicalFallback) 3800L else 1900L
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
                if (!useCanonicalFallback && canonicalUrl != null) {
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
                                        if (!useCanonicalFallback) {
                                            useCanonicalFallback = true
                                        } else {
                                            view?.loadUrl(fallback)
                                        }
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
                                    if (!useCanonicalFallback && canonicalUrl != null) {
                                        useCanonicalFallback = true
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
                                    if (!useCanonicalFallback && canonicalUrl != null) {
                                        useCanonicalFallback = true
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
                                    if (!useCanonicalFallback && canonicalUrl != null) {
                                        useCanonicalFallback = true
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
