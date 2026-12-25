package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Strength
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val rating = Strength.ratePassphrase(pass)

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        val chosen = pass.toCharArray()
        scope.launch {
            note = withContext(Dispatchers.IO) {
                try {
                    val out = context.contentResolver.openOutputStream(uri, "w") ?: throw java.io.IOException(Str.t(R.string.could_not_open_that_location))
                    Runtime.exportBackup(out, chosen)
                    true to Str.t(R.string.backup_saved_it_can_only_be)
                } catch (e: Exception) {
                    false to Str.f(R.string.the_backup_could_not_be_saved, Words.why(e))
                } finally {
                    chosen.fill('\u0000')
                }
            }
            busy = false
            if (note?.first == true) { pass = ""; again = "" }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Str.t(R.string.backup), fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Str.t(R.string.back)) } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Heading(Str.t(R.string.save_a_backup_file))
            Text(
                Str.t(R.string.with_no_server_your_messages_contacts),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(Str.t(R.string.choose_a_passphrase_for_the_file), fontWeight = FontWeight.SemiBold)
            Text(
                Str.t(R.string.this_is_separate_from_your_app),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecretField(pass, { pass = it; note = null }, isPin = false, label = Str.t(R.string.backup_passphrase), enabled = !busy, imeAction = ImeAction.Next)
            if (pass.isNotEmpty()) StrengthMeter(rating)
            SecretField(again, { again = it; note = null }, isPin = false, label = Str.t(R.string.passphrase_again), enabled = !busy)
            Busy(busy, Str.t(R.string.writing_the_backup)) {
                Button(
                    enabled = rating.level >= Strength.Level.GOOD && again.isNotEmpty(),
                    onClick = {
                        if (pass != again) {
                            note = false to Str.t(R.string.the_two_passphrases_dont_match)
                        } else {
                            Runtime.leavingForPicker()
                            val day = SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(Date())
                            try {
                                save.launch("backchannel-$day.bcbackup")
                            } catch (e: Exception) {
                                note = false to Str.t(R.string.no_file_manager_was_found_on)
                            }
                        }
                    },
                ) { Text(Str.t(R.string.choose_where_to_save_it)) }
            }
            if (pass.isNotEmpty() && rating.level < Strength.Level.GOOD) {
                Text(Str.t(R.string.the_passphrase_needs_to_be_rated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Note(note)

            HorizontalDivider()
            Heading(Str.t(R.string.things_to_know))
            Bullet(Str.t(R.string.a_backup_is_a_snapshot_anything))
            Bullet(Str.t(R.string.to_restore_install_backchannel_on_the))
            Bullet(Str.t(R.string.use_a_backup_on_one_phone))
            Bullet(Str.t(R.string.after_restoring_your_phone_sets_up))
            Bullet(Str.t(R.string.your_app_pin_fingerprint_setting_and))
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Text("•  $text", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
