package com.example.ui

import android.content.Context
import android.net.Uri
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat

private val SUPPORTED_KEYBOARD_MEDIA_MIMES = arrayOf(
    "image/gif",
    "image/webp",
    "image/png",
    "image/jpeg",
    "image/*",
)

/**
 * Native EditText wired with EditorInfoCompat.setContentMimeTypes, InputConnectionCompat,
 * and ViewCompat.setOnReceiveContentListener so Gboard (Tenor GIFs, Emoji Kitchen, Stickers),
 * Samsung Keyboard, and SwiftKey enable and commit media directly on all Android versions.
 */
private class RichContentEditText(context: Context) : EditText(context) {
    var onCommitMedia: ((uri: Uri, mimeType: String?, linkUri: String?, onDone: () -> Unit) -> Unit)? = null
    var isSyncingText: Boolean = false

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val ic = super.onCreateInputConnection(outAttrs) ?: return null
        EditorInfoCompat.setContentMimeTypes(outAttrs, SUPPORTED_KEYBOARD_MEDIA_MIMES)
        val callback = InputConnectionCompat.OnCommitContentListener { inputContentInfo, flags, _ ->
            val hasGrant = (flags and InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0
            if (hasGrant) {
                val granted = runCatching {
                    inputContentInfo.requestPermission()
                    true
                }.getOrDefault(false)
                if (!granted) return@OnCommitContentListener false
            }
            val uri = inputContentInfo.contentUri
            val description = inputContentInfo.description
            val mime = (0 until description.mimeTypeCount)
                .mapNotNull { description.getMimeType(it) }
                .firstOrNull { it.startsWith("image/", ignoreCase = true) }
                ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
            val linkUri = inputContentInfo.linkUri?.toString()
            val handler = onCommitMedia
            if (handler != null) {
                handler(uri, mime, linkUri) {
                    if (hasGrant) {
                        runCatching { inputContentInfo.releasePermission() }
                    }
                }
                true
            } else {
                if (hasGrant) {
                    runCatching { inputContentInfo.releasePermission() }
                }
                false
            }
        }
        return InputConnectionCompat.createWrapper(ic, outAttrs, callback)
    }
}

@Composable
fun RichContentChatInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    maxLength: Int = 2000,
    onMediaReceived: (uri: Uri, mimeType: String?, linkUri: String?, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnMediaReceived by rememberUpdatedState(onMediaReceived)
    var isFocused by remember { mutableStateOf(false) }

    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(width = if (isFocused) 1.5.dp else 1.dp, color = borderColor),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_message_input"),
                factory = { ctx ->
                    RichContentEditText(ctx).apply {
                        background = null
                        setPadding(0, 0, 0, 0)
                        gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        inputType = InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                            InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
                        maxLines = 4
                        isVerticalScrollBarEnabled = true
                        filters = arrayOf(InputFilter.LengthFilter(maxLength))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                        setTextColor(textColor)
                        setHintTextColor(hintColor)
                        hint = placeholder
                        contentDescription = placeholder
                        setText(value)
                        setSelection(value.length)

                        onFocusChangeListener = View.OnFocusChangeListener { _, focused ->
                            isFocused = focused
                        }

                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                            override fun afterTextChanged(s: Editable?) {
                                if (!isSyncingText) {
                                    latestOnValueChange(s?.toString().orEmpty().take(maxLength))
                                }
                            }
                        })

                        onCommitMedia = { uri, mime, linkUri, onDone ->
                            latestOnMediaReceived(uri, mime, linkUri, onDone)
                        }

                        // Android 12+ ReceiveContent support (Gboard, clipboard images/GIFs, drag & drop)
                        ViewCompat.setOnReceiveContentListener(
                            this,
                            SUPPORTED_KEYBOARD_MEDIA_MIMES,
                        ) { _, payload ->
                            val split = payload.partition { item -> item.uri != null }
                            val uriContent = split.first
                            val remaining = split.second
                            if (uriContent != null) {
                                val clip = uriContent.clip
                                val desc = clip.description
                                val mime = (0 until desc.mimeTypeCount)
                                    .mapNotNull { desc.getMimeType(it) }
                                    .firstOrNull { it.startsWith("image/", ignoreCase = true) }
                                val linkUri = uriContent.linkUri?.toString()
                                val firstUri = clip.getItemAt(0)?.uri
                                if (firstUri != null) {
                                    latestOnMediaReceived(firstUri, mime, linkUri) {}
                                }
                            }
                            remaining
                        }
                    }
                },
                update = { editText ->
                    editText.setTextColor(textColor)
                    editText.setHintTextColor(hintColor)
                    if (editText.hint?.toString() != placeholder) {
                        editText.hint = placeholder
                        editText.contentDescription = placeholder
                    }
                    editText.onCommitMedia = { uri, mime, linkUri, onDone ->
                        latestOnMediaReceived(uri, mime, linkUri, onDone)
                    }
                    if (editText.text?.toString().orEmpty() != value) {
                        editText.isSyncingText = true
                        editText.setText(value)
                        editText.setSelection(value.length.coerceAtMost(editText.text?.length ?: 0))
                        editText.isSyncingText = false
                    }
                },
            )
        }
    }
}
