package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Contact
import uk.jj.backchannel.core.Content
import uk.jj.backchannel.core.Message
import uk.jj.backchannel.media.Photos
import uk.jj.backchannel.media.Scratch
import uk.jj.backchannel.media.VoicePlayer
import java.io.File

private const val PAGE_SIZE = 80
private class ChatData(val contact: Contact?, val messages: List<Message>, val previous: Long? = null)

/** Owned by the activity's ViewModel. Never saved in the activity state or to preferences. */
class ChatEditor {
    val draft = mutableStateOf("")
    val capture = mutableStateOf<File?>(null)
    val preview = mutableStateOf<Photos.Prepared?>(null)
    val caption = mutableStateOf("")
    val request = mutableStateOf<Pair<Uri, File?>?>(null)
    val firstId = mutableStateOf<Long?>(null)

    fun clear() {
        draft.value = ""
        caption.value = ""
        preview.value = null
        firstId.value = null
        val files = listOfNotNull(capture.value, request.value?.second)
        capture.value = null
        request.value = null
        if (files.isNotEmpty()) kotlin.concurrent.thread(isDaemon = true) { files.forEach { Scratch.wipe(it) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(contactId: Long, onBack: () -> Unit, editor: ChatEditor = remember(contactId) { ChatEditor() }) {
    val context = LocalContext.current
    val changes by Runtime.changes.collectAsState()
    var firstId by editor.firstId
    val anchor = firstId
    val data by produceState<ChatData?>(initialValue = null, changes, contactId, anchor) {
        value = withContext(Dispatchers.IO) {
            val s = Runtime.storage ?: return@withContext ChatData(null, emptyList())
            val rows = if (anchor == null) s.messagesFor(contactId, PAGE_SIZE) else s.messagesFrom(contactId, anchor)
            val before = rows.firstOrNull()?.id ?: anchor
            val older = before?.let { s.messagesFor(contactId, PAGE_SIZE, it).firstOrNull()?.id }
            ChatData(s.contactById(contactId), rows, older)
        }
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var choosingTimer by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var photoRequest by editor.request
    val preparing = photoRequest != null
    var pendingPhoto by editor.preview
    var viewing by remember { mutableStateOf<Long?>(null) }
    var captureFile by editor.capture
    val listState = rememberLazyListState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    val window = LocalWindowInfo.current
    val unobscured = state == Lifecycle.State.RESUMED && window.isWindowFocused &&
        !menu && !renaming && !deleting && !choosingTimer && problem == null &&
        pendingPhoto == null && viewing == null && !preparing && captureFile == null
    val current = data
    val newestId = current?.messages?.lastOrNull()?.id
    val atBottom by remember { androidx.compose.runtime.derivedStateOf {
        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
    } }
    DisposableEffect(contactId, unobscured, atBottom) {
        if (unobscured && atBottom) Runtime.openChat = contactId
        onDispose { if (Runtime.openChat == contactId) Runtime.openChat = null }
    }
    DisposableEffect(contactId) { onDispose { VoicePlayer.stop() } }
    LaunchedEffect(newestId) {
        if (newestId != null && atBottom && !listState.isScrollInProgress) listState.scrollToItem(0)
    }
    // Keep the oldest loaded key stable as new rows arrive. Fetch the preceding page
    // when the reader reaches the old end. LazyColumn anchors on stable message IDs.
    LaunchedEffect(current?.previous, current?.messages?.firstOrNull()?.id, anchor) {
        val first = current?.messages?.firstOrNull()?.id
        if (firstId == null && first != null) {
            firstId = first
            return@LaunchedEffect
        }
        val previous = current?.previous ?: return@LaunchedEffect
        if (first == null) {
            // All rows in this window expired together. There is no scroll target left.
            if (previous < (firstId ?: Long.MAX_VALUE)) firstId = previous
            return@LaunchedEffect
        }
        snapshotFlow {
            val info = listState.layoutInfo
            info.totalItemsCount > 0 && info.visibleItemsInfo.any { it.index >= info.totalItemsCount - 4 }
        }.collect { nearStart -> if (nearStart && previous < (firstId ?: Long.MAX_VALUE)) firstId = previous }
    }
    LaunchedEffect(contactId, current, unobscured) {
        if (!unobscured || current == null) return@LaunchedEffect
        val candidates = current.messages.filter { !it.outgoing && !it.seen && it.kind in Message.WRITTEN }
            .mapTo(HashSet()) { it.id }
        if (candidates.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            info.visibleItemsInfo.mapNotNull { row ->
                val id = row.key as? Long ?: return@mapNotNull null
                val pixels = minOf(row.offset + row.size, info.viewportEndOffset) - maxOf(row.offset, info.viewportStartOffset)
                val threshold = minOf(row.size, info.viewportEndOffset - info.viewportStartOffset)
                id.takeIf { id in candidates && threshold > 0 && pixels * 2 >= threshold }
            }.toSet()
        }.collectLatest { visible ->
            if (visible.isEmpty()) return@collectLatest
            delay(200)
            if (lifecycle.currentState == Lifecycle.State.RESUMED && window.isWindowFocused &&
                !Runtime.screensLocked.value && viewing == null && pendingPhoto == null) {
                withContext(Dispatchers.IO) { Runtime.node?.markRead(contactId, visible) }
            }
        }
    }
    if (current != null && current.contact == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val contact = current?.contact
    val messages = current?.messages.orEmpty()
    val waiting = messages.count { it.outgoing && it.status == Message.QUEUED }
    val usable = contact != null && contact.state != Contact.REFUSED

    // ---- attaching a photo: shrink it and strip its hidden details, then show it before sending
    fun usePhoto(uri: Uri, scratch: File?) {
        photoRequest = uri to scratch
    }
    // A new composition can continue an in-flight preparation after a resize. Don't
    // delete the capture until a live composition has accepted the result.
    val request = photoRequest
    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            try { Photos.prepare(context, request.first) } catch (_: Exception) { null }
        }
        if (photoRequest != request) return@LaunchedEffect
        photoRequest = null
        if (result == null) problem = Str.t(R.string.that_picture_could_not_be_opened) else pendingPhoto = result
        withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) { Scratch.wipe(request.second) }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) usePhoto(uri, null)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val f = captureFile
        captureFile = null
        if (saved && f != null) {
            usePhoto(FileProvider.getUriForFile(context, context.packageName + ".files", f), f)
        } else {
            Scratch.wipe(f)
        }
    }
    fun openCamera() {
        try {
            val f = File(Scratch.dir(context, "capture"), "photo-${System.nanoTime()}.jpg")
            captureFile = f
            Runtime.leavingForPicker()
            takePhoto.launch(FileProvider.getUriForFile(context, context.packageName + ".files", f))
        } catch (e: Exception) {
            captureFile = null
            problem = Str.t(R.string.the_camera_could_not_be_opened)
        }
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) openCamera() else problem = Str.t(R.string.backchannel_needs_the_camera_permission_to)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (contact != null) Avatar(contact.shownName, contact.photo, 36.dp, Modifier.padding(end = 10.dp))
                        Column {
                            if (contact != null && contact.shownName != contact.name) Label(contact.shownName, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            else Text(contact?.name ?: "", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = when {
                                contact == null -> ""
                                contact.state == Contact.PENDING -> Str.t(R.string.waiting_to_reach_their_phone)
                                contact.state == Contact.REFUSED -> Str.t(R.string.invite_refused)
                                waiting > 0 -> Str.t(R.string.waiting_for_them_to_come_online)
                                contact.lastSeenAt > 0 -> Str.f(R.string.last_connected, shortTime(context, contact.lastSeenAt))
                                else -> Str.t(R.string.connected)
                            }
                            // The status shortens if it has to; the timer always stays visible.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    sub, style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (contact != null && contact.timerS > 0) {
                                    Icon(
                                        Glyphs.Timer, contentDescription = Str.t(R.string.disappearing_messages_on),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 8.dp, end = 3.dp).size(13.dp),
                                    )
                                    Text(
                                        timerLabel(contact.timerS), style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary, maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Str.t(R.string.back)) }
                },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = Str.t(R.string.more)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(Str.t(R.string.disappearing_messages)) }, enabled = usable, onClick = { menu = false; choosingTimer = true })
                        DropdownMenuItem(text = { Text(Str.t(R.string.name_and_picture)) }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text(Str.t(R.string.delete_contact)) }, onClick = { menu = false; deleting = true })
                    }
                },
            )
        },
        bottomBar = {
            ChatInput(
                enabled = usable,
                busy = preparing,
                draftState = editor.draft,
                onSendText = { text ->
                    val node = Runtime.node
                    if (node != null) try {
                        node.sendText(contactId, text)
                        editor.draft.value = ""
                    } catch (_: Exception) {
                        problem = Str.t(R.string.could_not_save_your_message_your)
                    }
                },
                onSendVoice = { clip ->
                    try {
                        Runtime.node?.sendMedia(contactId, Content.MEDIA_VOICE, clip.audio, 0, 0, clip.durationMs)
                    } catch (e: IllegalArgumentException) {
                        problem = Words.show(e.message)
                    }
                },
                onPickPhoto = {
                    Runtime.leavingForPicker()
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onTakePhoto = {
                    if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        openCamera()
                    } else {
                        askCamera.launch(Manifest.permission.CAMERA)
                    }
                },
                onProblem = { problem = it },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            when (contact?.state) {
                Contact.PENDING -> Banner(
                    Str.t(R.string.your_phone_is_trying_to_reach),
                )
                Contact.REFUSED -> Banner(
                    Str.t(R.string.their_phone_refused_this_invite_it),
                )
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(messages.asReversed(), key = { it.id }) { m ->
                    MessageRow(m, contactName = contact?.shownName ?: "", onOpenPhoto = { viewing = m.id })
                }
            }
        }
    }

    pendingPhoto?.let { photo ->
        PhotoPreviewDialog(
            photo = photo,
            captionState = editor.caption,
            onCancel = { pendingPhoto = null; editor.caption.value = "" },
            onSend = { caption ->
                pendingPhoto = null
                editor.caption.value = ""
                try {
                    Runtime.node?.sendMedia(contactId, Content.MEDIA_PHOTO, photo.jpeg, photo.width, photo.height, 0, caption)
                } catch (e: IllegalArgumentException) {
                    problem = Words.show(e.message)
                }
            },
        )
    }
    viewing?.let { id ->
        val photo = messages.firstOrNull { it.id == id }
        if (photo != null) PhotoViewer(
            messageId = id,
            onClose = { viewing = null },
            onDisplayed = {
                // A quick tap can open the viewer before the chat's visibility debounce.
                // Mark just this picture when decoded, never messages behind the dialog.
                if (!photo.outgoing && !photo.seen && !Runtime.screensLocked.value) {
                    withContext(Dispatchers.IO) { Runtime.node?.markRead(contactId, setOf(id)) }
                }
            },
        )
        LaunchedEffect(id, photo?.expiresAt) {
            val deadline = photo?.expiresAt
            if (deadline == 0L) return@LaunchedEffect
            if (deadline != null) delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
            Pictures.remove("thumb:$id")
            if (viewing == id) viewing = null
            withContext(Dispatchers.IO) { Runtime.node?.sweep() }
        }
    }

    problem?.let { text ->
        AlertDialog(
            onDismissRequest = { problem = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { problem = null }) { Text(Str.t(R.string.ok)) } },
        )
    }

    if (choosingTimer && contact != null) {
        var chosen by remember { mutableStateOf(contact.timerS) }
        AlertDialog(
            onDismissRequest = { choosingTimer = false },
            title = { Text(Str.t(R.string.disappearing_messages)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        Str.t(R.string.new_messages_in_this_chat_delete),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    val choices = if (contact.timerS in TIMER_CHOICES) TIMER_CHOICES else TIMER_CHOICES + contact.timerS
                    for (seconds in choices) {
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = chosen == seconds, role = Role.RadioButton, onClick = { chosen = seconds }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = chosen == seconds, onClick = null, modifier = Modifier.padding(8.dp))
                            Text(timerLabel(seconds))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosingTimer = false; Runtime.node?.setTimer(contactId, chosen) }) { Text(Str.t(R.string.set)) }
            },
            dismissButton = { TextButton(onClick = { choosingTimer = false }) { Text(Str.t(R.string.cancel)) } },
        )
    }

    if (renaming && contact != null) {
        var name by remember { mutableStateOf(contact.shownName) }
        var picked by remember { mutableStateOf<PickedContact?>(null) }
        val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) {
                val p = readPickedContact(context, uri)
                if (p == null) problem = Str.t(R.string.that_address_book_entry_could_not) else {
                    picked = p
                    if (p.name.isNotBlank()) name = p.name.take(Content.MAX_NAME)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(Str.t(R.string.name_and_picture)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.take(Content.MAX_NAME) }, singleLine = true,
                        label = { Text(Str.t(R.string.name)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                    TextButton(onClick = {
                        Runtime.leavingForPicker()
                        try { pickContact.launch(null) } catch (e: Exception) { problem = Str.t(R.string.no_address_book_app_was_found) }
                    }) { Text(Str.t(R.string.choose_from_address_book)) }
                    Text(
                        when {
                            picked?.photo != null -> Str.t(R.string.their_name_and_picture_will_be)
                            picked != null -> Str.t(R.string.their_name_will_be_copied_that)
                            else -> Str.t(R.string.copies_the_name_and_picture_of_2)
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val p = picked
                        if (p != null) Runtime.node?.linkContact(contactId, name, p.photo) else Runtime.node?.renameContact(contactId, name)
                        renaming = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text(Str.t(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(Str.t(R.string.cancel)) } },
        )
    }
    if (deleting && contact != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(Str.f(R.string.delete, contact.shownName)) },
            text = { Text(Str.t(R.string.this_removes_the_contact_every_message)) },
            confirmButton = {
                TextButton(onClick = { deleting = false; Runtime.node?.deleteContact(contactId); onBack() }) {
                    Text(Str.t(R.string.delete_2), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(Str.t(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Banner(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
