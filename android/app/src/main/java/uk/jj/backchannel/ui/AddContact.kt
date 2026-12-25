package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Content
import uk.jj.backchannel.core.Invite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddContactScreen(onBack: () -> Unit, onAdded: (Long) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Str.t(R.string.add_contact), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Str.t(R.string.back)) }
                },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(Str.t(R.string.my_code)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(Str.t(R.string.add_someone)) })
            }
            if (tab == 0) MyCode() else AddSomeone(onAdded)
        }
    }
}

@Composable
private fun MyCode() {
    val context = LocalContext.current
    val changes by Runtime.changes.collectAsState()
    val tor by Runtime.tor.collectAsState()
    var generation by remember { mutableIntStateOf(0) }
    // The code can only be made once Tor has given this phone its address.
    val code by produceState<String?>(initialValue = null, changes, generation) {
        value = withContext(Dispatchers.IO) {
            val node = Runtime.node
            if (node?.selfOnion == null) null else node.invite(fresh = false).encode()
        }
    }
    val qr = remember(code) { code?.let { qrBitmap(it) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val text = code
        if (tor.phase == uk.jj.backchannel.net.TorStatus.Phase.FAILED) {
            Text(tor.error?.let { Words.show(it) } ?: Str.t(R.string.could_not_start_tor), textAlign = TextAlign.Center)
            Button(onClick = { Runtime.retryNetwork() }) { Text(Str.t(R.string.retry)) }
            if (text == null || qr == null) return@Column
        }
        if (text == null || qr == null) {
            CircularProgressIndicator(Modifier.padding(top = 48.dp).size(32.dp), strokeWidth = 3.dp)
            Text(Str.t(R.string.getting_your_address_ready_this_takes), textAlign = TextAlign.Center)
            return@Column
        }
        Text(
            Str.t(R.string.have_the_other_person_scan_this),
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp),
        ) {
            Image(bitmap = qr.asImageBitmap(), contentDescription = Str.t(R.string.your_backchannel_code), modifier = Modifier.fillMaxSize())
        }
        Text(
            Str.t(R.string.cant_meet_send_the_invite_as),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { shareInvite(context, text) }) { Label(Str.t(R.string.send_invite)) }
            OutlinedButton(onClick = { copySensitive(context, inviteMessage(text)) }) { Label(Str.t(R.string.copy)) }
        }
        TextButton(
            onClick = {
                Runtime.node?.let { n ->
                    if (n.selfOnion != null) n.invite(fresh = true)
                    generation++
                }
            },
        ) { Text(Str.t(R.string.make_a_new_code)) }
        Text(
            Str.t(R.string.one_code_adds_one_person_and),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddSomeone(onAdded: (Long) -> Unit) {
    val context = LocalContext.current
    var pasted by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Invite?>(null) }

    fun take(text: String?) {
        val invite = text?.let { Invite.parse(it) }
        when {
            invite == null -> error = Str.t(R.string.that_isnt_a_backchannel_invite)
            invite.onion == Runtime.node?.selfOnion -> error = Str.t(R.string.that_is_your_own_code)
            else -> {
                error = null
                found = invite
            }
        }
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.contents != null) take(result.contents)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(Str.t(R.string.in_person), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(Str.t(R.string.ask_them_to_open_add_contact), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = {
                Runtime.leavingForPicker()
                scanner.launch(
                    ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt(Str.t(R.string.point_the_camera_at_their_backchannel))
                        .setBeepEnabled(false)
                        .setOrientationLocked(true),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(Str.t(R.string.scan_their_code)) }

        Text(Str.t(R.string.from_an_invite_they_sent), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
        Text(Str.t(R.string.copy_the_whole_message_they_sent), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = pasted,
            onValueChange = { pasted = it.take(4000); error = null },
            label = { Text(Str.t(R.string.invite)) },
            minLines = 3, maxLines = 5,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (clip.isNullOrBlank()) error = Str.t(R.string.nothing_copied_to_paste) else { pasted = clip.take(4000); error = null }
                },
            ) { Label(Str.t(R.string.paste)) }
            Button(onClick = { take(pasted) }, enabled = pasted.isNotBlank()) { Label(Str.t(R.string.add)) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    found?.let { invite ->
        var name by remember(invite) { mutableStateOf("") }
        var picked by remember(invite) { mutableStateOf<PickedContact?>(null) }
        val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) {
                val p = readPickedContact(context, uri)
                if (p != null) {
                    picked = p
                    if (p.name.isNotBlank()) name = p.name.take(Content.MAX_NAME)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text(Str.t(R.string.name_this_contact)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Str.t(R.string.leave_it_blank_to_use_the))
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.take(Content.MAX_NAME) }, singleLine = true,
                        label = { Text(Str.t(R.string.name_optional)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                    TextButton(onClick = {
                        Runtime.leavingForPicker()
                        try { pickContact.launch(null) } catch (e: Exception) { error = Str.t(R.string.no_address_book_app_was_found) }
                    }) { Text(Str.t(R.string.choose_from_address_book)) }
                    Text(
                        when {
                            picked?.photo != null -> Str.t(R.string.their_name_and_picture_will_be)
                            picked != null -> Str.t(R.string.their_name_will_be_copied_from)
                            else -> Str.t(R.string.copies_the_name_and_picture_of)
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val node = Runtime.node
                        val p = picked
                        found = null
                        if (node != null) {
                            try {
                                val id = node.addFromInvite(invite, name)
                                if (p != null) node.linkContact(id, name, p.photo)
                                onAdded(id)
                            } catch (e: IllegalArgumentException) {
                                error = Words.show(e.message)
                            }
                        }
                    },
                ) { Text(Str.t(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { found = null }) { Text(Str.t(R.string.cancel)) } },
        )
    }
}

private fun inviteMessage(code: String): String =
    Str.f(R.string.add_me_on_backchannel_copy_this, code)

private fun shareInvite(context: Context, code: String) {
    Runtime.leavingForPicker()
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, inviteMessage(code))
    context.startActivity(Intent.createChooser(send, Str.t(R.string.send_invite)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Copies text and asks Android not to show it in the clipboard preview. */
private fun copySensitive(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText(Str.t(R.string.backchannel_invite), text)
    if (Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    cm.setPrimaryClip(clip)
}

private fun qrBitmap(text: String, size: Int = 640): Bitmap {
    val hints = mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * size + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
