package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.ImagePresets
import com.example.core.bitmapToCompressedBase64
import com.example.core.uriToCompressedBase64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max

private const val MAX_VIDEO_DURATION_MS = 10_000L
private const val HOLD_THRESHOLD_MS = 260L
private const val VIDEO_FILE_SIZE_LIMIT_BYTES = 610_000L
private const val VIDEO_BITRATE_BPS = 340_000
private const val COMBINED_BASE64_LIMIT = 910_000

private sealed interface SnapDraft {
    data class Photo(
        val bitmap: Bitmap,
        val imageBase64: String,
    ) : SnapDraft

    data class Video(
        val filePath: String,
        val thumbnailBase64: String,
        val videoBase64: String,
    ) : SnapDraft
}

/**
 * Full-screen in-app CameraX screen for 24-hour Snaps.
 * Single tap shutter = Photo Snap. Press & hold shutter = Video Snap (up to 10s).
 * Protected with FLAG_SECURE so screenshots/recordings are blocked everywhere.
 */
@Composable
fun InAppSnapCameraDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSendSnap: (
        imageBase64: String,
        caption: String?,
        mediaType: String,
        videoBase64: String?,
    ) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashOn by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<SnapDraft?>(null) }
    var caption by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordElapsedMs by remember { mutableLongStateOf(0L) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var previewMuted by remember { mutableStateOf(false) }

    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var tempVideoFile by remember { mutableStateOf<File?>(null) }
    var isPreviewAttached by remember { mutableStateOf(false) }
    var isCameraStreaming by remember { mutableStateOf(false) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
    }

    // Track actual window attachment so CameraX never binds to a detached PreviewView
    DisposableEffect(previewView) {
        isPreviewAttached = previewView.isAttachedToWindow
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                isPreviewAttached = true
            }

            override fun onViewDetachedFromWindow(v: View) {
                isPreviewAttached = false
                isCameraStreaming = false
            }
        }
        previewView.addOnAttachStateChangeListener(listener)
        onDispose {
            previewView.removeOnAttachStateChangeListener(listener)
        }
    }

    // Observe preview stream state so we show a crisp loading spinner until frames flow
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = Observer<PreviewView.StreamState> { state ->
            isCameraStreaming = state == PreviewView.StreamState.STREAMING
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose {
            previewView.previewStreamState.removeObserver(observer)
        }
    }

    fun clearDraftAndTempFiles() {
        (draft as? SnapDraft.Video)?.let { runCatching { File(it.filePath).delete() } }
        tempVideoFile?.let { runCatching { it.delete() } }
        tempVideoFile = null
        draft = null
        caption = ""
        statusMessage = null
        previewMuted = false
    }

    // Bind CameraX only after PreviewView is attached and laid out in the Activity window
    LaunchedEffect(hasCameraPermission, lensFacing, draft == null, isPreviewAttached) {
        if (!hasCameraPermission || draft != null) {
            isCameraStreaming = false
            runCatching { cameraProviderRef?.unbindAll() }
            return@LaunchedEffect
        }
        if (!isPreviewAttached) return@LaunchedEffect

        var cancelled = false
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (cancelled) return@addListener
            previewView.post {
                if (cancelled || !previewView.isAttachedToWindow || draft != null) return@post
                runCatching {
                    val provider = providerFuture.get()
                    cameraProviderRef = provider
                    provider.unbindAll()

                    val requestedSelector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()
                    val resolvedFacing = when {
                        provider.hasCamera(requestedSelector) -> lensFacing
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.LENS_FACING_BACK
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.LENS_FACING_FRONT
                        else -> {
                            statusMessage = "No camera found on this device."
                            return@post
                        }
                    }
                    if (resolvedFacing != lensFacing) {
                        lensFacing = resolvedFacing
                    }
                    val selector = CameraSelector.Builder()
                        .requireLensFacing(resolvedFacing)
                        .build()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imgCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(
                            if (flashOn && resolvedFacing == CameraSelector.LENS_FACING_BACK) {
                                ImageCapture.FLASH_MODE_ON
                            } else {
                                ImageCapture.FLASH_MODE_OFF
                            }
                        )
                        .build()

                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.from(
                                Quality.LOWEST,
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                            )
                        )
                        .setTargetVideoEncodingBitRate(VIDEO_BITRATE_BPS)
                        .build()
                    val vidCapture = VideoCapture.withOutput(recorder)

                    var boundVideo = false
                    val boundCamera = try {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture, vidCapture).also {
                            boundVideo = true
                        }
                    } catch (_: Exception) {
                        // Fallback if a device camera doesn't support simultaneous Preview + Image + Video
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture)
                    }

                    cameraRef = boundCamera
                    imageCaptureRef = imgCapture
                    videoCaptureRef = if (boundVideo) vidCapture else null
                    statusMessage = null
                }.onFailure {
                    statusMessage = "Camera preview unavailable on this device."
                }
            }
        }, ContextCompat.getMainExecutor(context))

        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            cancelled = true
        }
    }

    // Keep flash mode synced without full rebind when toggling
    LaunchedEffect(flashOn, lensFacing, imageCaptureRef) {
        imageCaptureRef?.flashMode =
            if (flashOn && lensFacing == CameraSelector.LENS_FACING_BACK) {
                ImageCapture.FLASH_MODE_ON
            } else {
                ImageCapture.FLASH_MODE_OFF
            }
    }

    // Auto-tick recording progress up to MAX_VIDEO_DURATION_MS
    LaunchedEffect(isRecording) {
        if (!isRecording) {
            recordElapsedMs = 0L
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (isRecording) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtMost(MAX_VIDEO_DURATION_MS)
            recordElapsedMs = elapsed
            if (elapsed >= MAX_VIDEO_DURATION_MS) {
                activeRecording?.stop()
                break
            }
            delay(40L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            cameraExecutor.shutdown()
            (draft as? SnapDraft.Video)?.let { runCatching { File(it.filePath).delete() } }
            tempVideoFile?.let { runCatching { it.delete() } }
        }
    }

    // Zero-permission Gallery fallback picker (Play Policy compliant)
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            statusMessage = null
            scope.launch {
                val b64 = uriToCompressedBase64(
                    context = context,
                    uri = uri,
                    maxEdgePx = ImagePresets.SNAP_MAX_EDGE_PX,
                    maxBytes = ImagePresets.SNAP_MAX_BYTES,
                )
                val previewBmp = withContext(Dispatchers.IO) {
                    if (b64 == null) null else runCatching {
                        val bytes = Base64.decode(b64, Base64.NO_WRAP)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull()
                }
                isProcessing = false
                if (b64 != null && previewBmp != null) {
                    draft = SnapDraft.Photo(bitmap = previewBmp, imageBase64 = b64)
                } else {
                    statusMessage = "Could not load that photo. Try another one."
                }
            }
        }
    }

    fun capturePhoto() {
        val capture = imageCaptureRef ?: return
        if (isProcessing || isRecording) return
        isProcessing = true
        statusMessage = null
        val photoFile = File(context.cacheDir, "loopin_cam_photo_${System.currentTimeMillis()}.jpg")
        val mirrorFront = lensFacing == CameraSelector.LENS_FACING_FRONT
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            decodeAndOrientBitmap(photoFile, mirrorFront)
                        }
                        runCatching { photoFile.delete() }
                        if (result == null) {
                            isProcessing = false
                            statusMessage = "Could not capture photo. Try again."
                            return@launch
                        }
                        val b64 = bitmapToCompressedBase64(
                            bitmap = result,
                            maxEdgePx = 1280,
                            maxBytes = 580_000,
                        )
                        isProcessing = false
                        if (b64 != null) {
                            draft = SnapDraft.Photo(bitmap = result, imageBase64 = b64)
                        } else {
                            result.recycle()
                            statusMessage = "Photo compression failed. Try again."
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    runCatching { photoFile.delete() }
                    scope.launch {
                        isProcessing = false
                        statusMessage = "Couldn't take photo. Please try again."
                    }
                }
            }
        )
    }

    fun stopVideoRecording() {
        runCatching { cameraRef?.cameraControl?.enableTorch(false) }
        val rec = activeRecording ?: return
        activeRecording = null
        isRecording = false
        rec.stop()
    }

    fun startVideoRecording() {
        val vidCapture = videoCaptureRef
        if (vidCapture == null) {
            statusMessage = "Video mode unavailable — tap for a photo Snap."
            return
        }
        if (isProcessing || isRecording) return
        statusMessage = null
        val outFile = File(context.cacheDir, "loopin_cam_video_${System.currentTimeMillis()}.mp4")
        tempVideoFile = outFile

        if (flashOn && lensFacing == CameraSelector.LENS_FACING_BACK) {
            runCatching { cameraRef?.cameraControl?.enableTorch(true) }
        }

        val fileOptions = FileOutputOptions.Builder(outFile)
            .setFileSizeLimit(VIDEO_FILE_SIZE_LIMIT_BYTES)
            .setDurationLimitMillis(MAX_VIDEO_DURATION_MS)
            .build()

        var pending = vidCapture.output.prepareRecording(context, fileOptions)
        val canUseAudio = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (canUseAudio) {
            pending = pending.withAudioEnabled()
        }

        isRecording = true
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Finalize -> {
                    runCatching { cameraRef?.cameraControl?.enableTorch(false) }
                    isRecording = false
                    activeRecording = null

                    val ok = !event.hasError() ||
                        event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED ||
                        event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED

                    if (!ok || !outFile.exists() || outFile.length() < 8_000L) {
                        runCatching { outFile.delete() }
                        tempVideoFile = null
                        statusMessage = "Hold a little longer to record a video Snap."
                        return@start
                    }

                    isProcessing = true
                    scope.launch {
                        val prepared = withContext(Dispatchers.IO) {
                            encodeVideoAndThumbnail(outFile)
                        }
                        isProcessing = false
                        if (prepared != null) {
                            draft = SnapDraft.Video(
                                filePath = outFile.absolutePath,
                                thumbnailBase64 = prepared.first,
                                videoBase64 = prepared.second,
                            )
                        } else {
                            runCatching { outFile.delete() }
                            tempVideoFile = null
                            statusMessage = "Video was too large. Try a shorter clip."
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    BackHandler(enabled = true) {
        if (!isRecording) {
            if (draft != null) {
                clearDraftAndTempFiles()
            } else {
                clearDraftAndTempFiles()
                onDismiss()
            }
        }
    }

    val auroraGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.secondary,
        )
    )

    // Render directly inside the main Activity window (no secondary Dialog window)
    // so ColorOS/Realme/OnePlus devices never show a black CameraX PreviewView.
    // MainActivity already enforces FLAG_SECURE globally for screenshot protection.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        when {
                // 1) Preview State (captured Photo or recorded looping Video)
                draft != null -> {
                    val activeDraft = draft!!
                    when (activeDraft) {
                        is SnapDraft.Photo -> {
                            Image(
                                bitmap = activeDraft.bitmap.asImageBitmap(),
                                contentDescription = "Snap preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        is SnapDraft.Video -> {
                            LoopingVideoPreview(
                                filePath = activeDraft.filePath,
                                muted = previewMuted,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Top controls: Retake + 24h pill + Mute toggle (for video)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        IconButton(
                            onClick = { clearDraftAndTempFiles() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .testTag("snap_retake_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Retake Snap", tint = Color.White)
                        }

                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.Black.copy(alpha = 0.5f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = if (activeDraft is SnapDraft.Video) Icons.Filled.Videocam
                                    else Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (activeDraft is SnapDraft.Video) "Video Snap · 24h" else "24h Snap",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                )
                            }
                        }

                        if (activeDraft is SnapDraft.Video) {
                            IconButton(
                                onClick = { previewMuted = !previewMuted },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .testTag("snap_preview_mute_button"),
                            ) {
                                Icon(
                                    imageVector = if (previewMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                    contentDescription = if (previewMuted) "Unmute preview" else "Mute preview",
                                    tint = Color.White,
                                )
                            }
                        } else {
                            Spacer(Modifier.size(48.dp))
                        }
                    }

                    // Bottom bar: caption + Send Snap gradient button
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = caption,
                                onValueChange = { caption = it.take(180) },
                                placeholder = {
                                    Text("Add a caption…", color = Color.White.copy(alpha = 0.7f))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(28.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.35f),
                                    focusedBorderColor = Color.White.copy(alpha = 0.85f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                                    cursorColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("snap_caption_input"),
                            )

                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(auroraGradient),
                            ) {
                                Button(
                                    onClick = {
                                        val cleanCaption = caption.trim().ifBlank { null }
                                        when (activeDraft) {
                                            is SnapDraft.Photo -> onSendSnap(
                                                activeDraft.imageBase64,
                                                cleanCaption,
                                                "IMAGE",
                                                null,
                                            )
                                            is SnapDraft.Video -> onSendSnap(
                                                activeDraft.thumbnailBase64,
                                                cleanCaption,
                                                "VIDEO",
                                                activeDraft.videoBase64,
                                            )
                                        }
                                        clearDraftAndTempFiles()
                                        onDismiss()
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White,
                                    ),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("submit_snap_button"),
                                ) {
                                    Text("Send", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send Snap",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 2) Camera Permission Needed
                !hasCameraPermission -> {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("close_snap_camera_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close camera", tint = Color.White)
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        Text(
                            text = "Camera needed for Snaps",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Tap to snap a photo or press & hold to record a 10s video right inside Loopin. Everything auto-deletes after 24 hours.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_camera_permission_button"),
                        ) {
                            Text("Allow Camera", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("snap_gallery_button"),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Pick from Gallery", color = Color.White)
                        }
                    }
                }

                // 3) Live In-App CameraX Viewfinder
                else -> {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (!isCameraStreaming && statusMessage == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            Text(
                                text = "Starting camera…",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }

                    // Minimal top overlay: Close | 24h Snap | Flash + Flip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (!isRecording) {
                                    clearDraftAndTempFiles()
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("close_snap_camera_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close camera", tint = Color.White)
                        }

                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.Black.copy(alpha = 0.48f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                if (isRecording) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF4D6D))
                                    )
                                    val secs = (recordElapsedMs / 1000L).coerceAtMost(10L)
                                    Text(
                                        text = "00:${secs.toString().padStart(2, '0')} / 00:10",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "24h Snap",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                IconButton(
                                    onClick = { flashOn = !flashOn },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .testTag("snap_flash_toggle_button"),
                                ) {
                                    Icon(
                                        imageVector = if (flashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                        contentDescription = if (flashOn) "Turn flash off" else "Turn flash on",
                                        tint = if (flashOn) MaterialTheme.colorScheme.secondary else Color.White,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (!isRecording) {
                                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                            CameraSelector.LENS_FACING_FRONT
                                        } else {
                                            CameraSelector.LENS_FACING_BACK
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("snap_flip_camera_button"),
                            ) {
                                Icon(
                                    Icons.Filled.Cameraswitch,
                                    contentDescription = "Switch camera",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    // Bottom shutter controls
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                    ) {
                        if (statusMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = statusMessage ?: "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            // Zero-permission Gallery shortcut
                            IconButton(
                                onClick = {
                                    if (!isRecording && !isProcessing) {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    .testTag("snap_gallery_button"),
                            ) {
                                Icon(
                                    Icons.Filled.AddPhotoAlternate,
                                    contentDescription = "Pick from Gallery",
                                    tint = Color.White,
                                )
                            }

                            // Center Dual-Action Shutter Button (Tap = Photo, Hold = Video)
                            val innerSize by animateDpAsState(
                                targetValue = if (isRecording) 34.dp else 64.dp,
                                label = "shutter_inner_size",
                            )
                            val innerCorner by animateDpAsState(
                                targetValue = if (isRecording) 10.dp else 32.dp,
                                label = "shutter_inner_corner",
                            )
                            val progressFraction = (recordElapsedMs.toFloat() / MAX_VIDEO_DURATION_MS.toFloat())
                                .coerceIn(0f, 1f)

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(92.dp)
                                    .pointerInput(isProcessing, lensFacing) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            if (isProcessing) return@awaitEachGesture
                                            var startedVideo = false
                                            val holdJob = scope.launch {
                                                delay(HOLD_THRESHOLD_MS)
                                                startedVideo = true
                                                startVideoRecording()
                                            }
                                            waitForUpOrCancellation()
                                            holdJob.cancel()
                                            if (startedVideo || isRecording) {
                                                stopVideoRecording()
                                            } else {
                                                capturePhoto()
                                            }
                                        }
                                    }
                                    .testTag("snap_shutter_button"),
                            ) {
                                // Progress ring while recording video
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 5.dp.toPx()
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = Stroke(width = strokeWidth),
                                    )
                                    if (isRecording && progressFraction > 0f) {
                                        drawArc(
                                            brush = auroraGradient,
                                            startAngle = -90f,
                                            sweepAngle = 360f * progressFraction,
                                            useCenter = false,
                                            style = Stroke(width = strokeWidth + 2.dp.toPx(), cap = StrokeCap.Round),
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(innerSize)
                                        .clip(RoundedCornerShape(innerCorner))
                                        .background(if (isRecording) Color(0xFFFF4D6D) else Color.White),
                                )
                            }

                            // Symmetric Camera Flip shortcut on bottom-right
                            IconButton(
                                onClick = {
                                    if (!isRecording && !isProcessing) {
                                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                            CameraSelector.LENS_FACING_FRONT
                                        } else {
                                            CameraSelector.LENS_FACING_BACK
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                            ) {
                                Icon(
                                    Icons.Filled.Cameraswitch,
                                    contentDescription = "Flip camera",
                                    tint = Color.White,
                                )
                            }
                        }

                        Text(
                            text = if (isRecording) "Release to preview video" else "Tap for Photo · Hold for Video (10s)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }

            if (isProcessing) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            text = "Preparing Snap…",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }
}

@Composable
private fun LoopingVideoPreview(
    filePath: String,
    muted: Boolean,
    modifier: Modifier = Modifier,
) {
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(muted, mediaPlayerRef) {
        val vol = if (muted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setZOrderMediaOverlay(false)
                (this as? SurfaceView)?.setSecure(true)
                setVideoPath(filePath)
                setOnPreparedListener { mp ->
                    mediaPlayerRef = mp
                    mp.isLooping = true
                    val vol = if (muted) 0f else 1f
                    mp.setVolume(vol, vol)
                    start()
                }
                setOnErrorListener { _, _, _ -> true }
            }
        },
        update = { vv ->
            val vol = if (muted) 0f else 1f
            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
            if (!vv.isPlaying) {
                runCatching { vv.start() }
            }
        },
        onRelease = { vv ->
            mediaPlayerRef = null
            runCatching { vv.stopPlayback() }
        },
        modifier = modifier,
    )
}

private fun decodeAndOrientBitmap(file: File, mirrorHorizontally: Boolean): Bitmap? {
    return runCatching {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull()
        val orientation = exif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (mirrorHorizontally) {
            matrix.postScale(-1f, 1f)
        }
        val transformed = if (matrix.isIdentity) raw else {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        }
        transformed
    }.getOrNull()
}

/**
 * Generates a tiny JPEG poster thumbnail and Base64-encodes both thumbnail and MP4 video
 * ensuring combined length stays cleanly under Firestore's 1 MiB document limit.
 */
private fun encodeVideoAndThumbnail(videoFile: File): Pair<String, String>? {
    return runCatching {
        val rawBytes = videoFile.readBytes()
        if (rawBytes.isEmpty()) return null
        val videoB64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)

        val retriever = MediaMetadataRetriever()
        val rawFrame: Bitmap? = try {
            retriever.setDataSource(videoFile.absolutePath)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            runCatching { retriever.release() }
        }
        val frame = rawFrame ?: return null

        val maxEdge = 480
        val longest = max(frame.width, frame.height)
        val scaled = if (longest > maxEdge) {
            val ratio = maxEdge.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                frame,
                (frame.width * ratio).toInt().coerceAtLeast(1),
                (frame.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else frame

        val out = ByteArrayOutputStream()
        var quality = 72
        do {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            quality -= 10
        } while (out.size() > 26_000 && quality >= 30)
        if (scaled !== frame) frame.recycle()
        scaled.recycle()

        val thumbB64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        if (thumbB64.length + videoB64.length > COMBINED_BASE64_LIMIT) {
            null
        } else {
            thumbB64 to videoB64
        }
    }.getOrNull()
}
