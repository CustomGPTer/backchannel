package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.MutableState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Attachment
import uk.jj.backchannel.core.Content
import uk.jj.backchannel.core.Message
import uk.jj.backchannel.media.Photos
import uk.jj.backchannel.media.VoicePlayer
import uk.jj.backchannel.media.VoiceRecorder

// ------------------------------------------------------------------ the bar you type in

@Composable
fun ChatInput(
    enabled: Boolean,
    busy: Boolean,
    draftState: MutableState<String>,
    onSendText: (String) -> Unit,
    onSendVoice: (VoiceRecorder.Clip) -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onProblem: (String) -> Unit,
) {
    val context = LocalContext.current
    var draft by draftState
    var attachMenu by remember { mutableStateOf(false) }
    val recorder = remember { VoiceRecorder(context.applicationContext) }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }

    fun finish(send: Boolean) {
        if (!recording) return
        recording = false
        if (!send) {
            recorder.cancel()
            return
        }
        val clip = recorder.finish()
        if (clip == null) onProblem(Str.t(R.string.that_recording_was_too_short)) else onSendVoice(clip)
    }

    fun startRecording() {
        try {
            VoicePlayer.stop()
            recorder.start(onLimit = { finish(send = true) })
            elapsed = 0
            recording = true
        } catch (e: Exception) {
            onProblem(Str.t(R.string.the_microphone_could_not_be_started))
        }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else onProblem(Str.t(R.string.backchannel_needs_the_microphone_permission_to))
    }

    DisposableEffect(Unit) { onDispose { recorder.cancel() } }
    // Leaving the app throws the recording away rather than leaving the microphone on.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { finish(send = false) }
    LaunchedEffect(recording) {
        while (recording) {
            elapsed = recorder.elapsedMs()
            delay(200)
        }
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (recording) {
                TextButton(onClick = { finish(send = false) }) { Text(Str.t(R.string.cancel)) }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                    Spacer(Modifier.width(8.dp))
                    Text(Str.f(R.string.recording, clock(elapsed)), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "  " + Str.f(R.string.of, clock(VoiceRecorder.MAX_MS.toLong())),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledIconButton(onClick = { finish(send = true) }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = Str.t(R.string.send_voice_note))
                }
            } else {
                Box {
                    if (busy) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 3.dp)
                    } else {
                        IconButton(onClick = { attachMenu = true }, enabled = enabled) {
                            Icon(Icons.Filled.Add, contentDescription = Str.t(R.string.attach_a_photo))
                        }
                    }
                    DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }) {
                        DropdownMenuItem(text = { Text(Str.t(R.string.photo_from_gallery)) }, onClick = { attachMenu = false; onPickPhoto() })
                        DropdownMenuItem(text = { Text(Str.t(R.string.take_a_photo)) }, onClick = { attachMenu = false; onTakePhoto() })
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        if (it.length <= Content.MAX_TEXT * 4) draft = it
                        else onProblem(Str.t(R.string.that_message_exceeds_32_000_characters))
                    },
                    placeholder = { Text(Str.t(R.string.message)) },
                    maxLines = 5,
                    enabled = enabled,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (draft.isBlank()) {
                    FilledIconButton(
                        onClick = {
                            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startRecording()
                            } else {
                                askMic.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        enabled = enabled,
                    ) { Icon(Glyphs.Mic, contentDescription = Str.t(R.string.record_a_voice_note)) }
                } else {
                    FilledIconButton(
                        onClick = { onSendText(draft) },
                        enabled = enabled,
                    ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = Str.t(R.string.send)) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ one line of the chat

@Composable
fun MessageRow(m: Message, contactName: String, onOpenPhoto: () -> Unit) {
    if (m.kind == Message.KIND_NOTE) {
        val seconds = m.body.toIntOrNull() ?: 0
        val text = when {
            m.outgoing -> if (seconds > 0) Str.f(R.string.you_set_messages_to_disappear_after, timerLabel(seconds)) else Str.t(R.string.you_turned_off_disappearing_messages)
            contactName.isBlank() -> if (seconds > 0) Str.f(R.string.they_set_messages_to_disappear_after, timerLabel(seconds)) else Str.t(R.string.they_turned_off_disappearing_messages)
            seconds > 0 -> Str.f(R.string.set_messages_to_disappear_after, contactName, timerLabel(seconds))
            else -> Str.f(R.string.turned_off_disappearing_messages, contactName)
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 24.dp),
        )
        return
    }
    val context = LocalContext.current
    val mine = m.outgoing
    val onBubble = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            when (m.kind) {
                Message.KIND_PHOTO -> {
                    PhotoThumb(m.id, onOpenPhoto)
                    if (m.body.isNotBlank()) {
                        SelectionContainer { Text(m.body, color = onBubble, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
                Message.KIND_VOICE -> VoiceRow(m.id, onBubble)
                else -> SelectionContainer { Text(m.body, color = onBubble) }
            }
            val status = when {
                !mine -> ""
                m.status == Message.QUEUED -> Str.t(R.string.waiting)
                m.status == Message.DELIVERED -> Str.t(R.string.delivered)
                m.status == Message.FAILED -> Str.t(R.string.not_delivered)
                else -> ""
            }
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.expireS > 0) {
                    Icon(
                        Glyphs.Timer, contentDescription = Str.f(R.string.disappears_after, timerLabel(m.expireS)),
                        tint = onBubble.copy(alpha = 0.7f), modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    shortTime(context, m.sentAt) + (if (status.isEmpty()) "" else " · $status"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (m.status == Message.FAILED) MaterialTheme.colorScheme.error else onBubble.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun PhotoThumb(messageId: Long, onOpen: () -> Unit) {
    val key = "thumb:$messageId"
    val image by produceState(initialValue = Pictures.get(key), messageId) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                Runtime.storage?.attachmentData(messageId)?.let { Photos.thumbnail(it, 720)?.asImageBitmap() }
            }?.also { Pictures.put(key, it) }
        }
    }
    val img = image
    if (img == null) {
        Box(
            Modifier.width(220.dp).height(165.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Glyphs.Photo, contentDescription = Str.t(R.string.photo), tint = Color.White.copy(alpha = 0.6f)) }
    } else {
        Image(
            bitmap = img,
            contentDescription = Str.t(R.string.photo_tap_to_view),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(240.dp)
                .heightIn(max = 320.dp)
                .aspectRatio((img.width.toFloat() / img.height).coerceIn(0.6f, 2.2f))
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpen),
        )
    }
}

@Composable
private fun VoiceRow(messageId: Long, tint: Color) {
    val scope = rememberCoroutineScope()
    val playing by VoicePlayer.playing.collectAsState()
    val paused by VoicePlayer.paused.collectAsState()
    val active = playing == messageId
    val isPlaying = active && !paused
    val info by produceState<Attachment?>(initialValue = null, messageId) {
        value = withContext(Dispatchers.IO) { Runtime.storage?.attachmentInfo(messageId) }
    }
    var position by remember { mutableIntStateOf(0) }
    LaunchedEffect(active, isPlaying) {
        while (isPlaying) {
            position = VoicePlayer.positionMs()
            delay(150)
        }
        position = if (active) VoicePlayer.positionMs() else 0
    }
    val length = info?.durationMs ?: 0
    Row(Modifier.width(220.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (active) {
                    VoicePlayer.pauseOrResume(messageId)
                } else {
                    scope.launch {
                        val audio = withContext(Dispatchers.IO) { Runtime.storage?.attachmentData(messageId) }
                        if (audio != null) VoicePlayer.play(messageId, audio)
                    }
                }
            },
        ) {
            Icon(
                if (isPlaying) Glyphs.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) Str.t(R.string.pause_voice_note) else if (active) Str.t(R.string.resume_voice_note) else Str.t(R.string.play_voice_note), tint = tint,
            )
        }
        LinearProgressIndicator(
            progress = { if (length > 0) (position.toFloat() / length).coerceIn(0f, 1f) else 0f },
            color = tint, trackColor = tint.copy(alpha = 0.25f),
            modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            clock(if (active) position.toLong() else length.toLong()),
            style = MaterialTheme.typography.labelMedium, color = tint,
        )
    }
}

// ------------------------------------------------------------------ photos, full size

@Composable
fun PhotoPreviewDialog(photo: Photos.Prepared, captionState: MutableState<String>, onCancel: () -> Unit, onSend: (String) -> Unit) {
    Dialog(onDismissRequest = onCancel) { PhotoPreview(photo, onCancel, onSend, captionState) }
}

/** The inside of the "send this photo?" pop-up, kept separate so it can be drawn in tests. */
@Composable
fun PhotoPreview(
    photo: Photos.Prepared, onCancel: () -> Unit, onSend: (String) -> Unit,
    captionState: MutableState<String> = remember(photo) { mutableStateOf("") },
) {
    var caption by captionState
    var tooLong by remember { mutableStateOf(false) }
    val image = remember(photo) { Photos.thumbnail(photo.jpeg, 1200)?.asImageBitmap() }
    run {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Str.t(R.string.send_this_photo), style = MaterialTheme.typography.titleLarge)
                if (image != null) {
                    Image(
                        bitmap = image, contentDescription = Str.t(R.string.the_photo_to_send), contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
                Text(
                    Str.f(R.string.shrunk_to_kb_location_camera_details, photo.width, photo.height, photo.jpeg.size / 1024),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = caption, onValueChange = {
                        tooLong = it.length > Content.MAX_TEXT
                        if (!tooLong) caption = it
                    }, isError = tooLong,
                    label = { Text(Str.t(R.string.caption_optional)) }, maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (tooLong) Text(Str.t(R.string.caption_exceeds_8_000_characters_previous), color = MaterialTheme.colorScheme.error)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text(Str.t(R.string.cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onSend(caption) }) { Text(Str.t(R.string.send)) }
                }
            }
        }
    }
}

/** Shows one photo filling the screen. Pinch to zoom, drag to move, double-tap to reset. */
@Composable
fun PhotoViewer(messageId: Long, onClose: () -> Unit, onDisplayed: suspend () -> Unit) {
    val image by produceState<ImageBitmap?>(initialValue = null, messageId) {
        value = withContext(Dispatchers.IO) {
            Runtime.storage?.attachmentData(messageId)?.let { Photos.thumbnail(it, 2048)?.asImageBitmap() }
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val gestures = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale == 1f) Offset.Zero else offset + pan
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val img = image
            val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
            val state by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
            LaunchedEffect(img, focused, state) {
                if (img != null && focused && state == Lifecycle.State.RESUMED) onDisplayed()
            }
            if (img != null) {
                Image(
                    bitmap = img, contentDescription = Str.t(R.string.photo), contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = {
                                scale = 1f
                                offset = Offset.Zero
                            })
                        }
                        .transformable(gestures)
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.systemBarsPadding().padding(8.dp)) {
                Icon(Icons.Filled.Close, contentDescription = Str.t(R.string.close), tint = Color.White)
            }
        }
    }
}
