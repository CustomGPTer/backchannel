package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Content
import uk.jj.backchannel.core.Strength
import uk.jj.backchannel.core.WrongSecretException
import uk.jj.backchannel.vault.Vault

@Composable
fun SetupFlow() {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var isPin by remember { mutableStateOf(true) }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Restoring from a backup uses the same lock steps, with one extra step for the file's passphrase.
    var restoreFrom by remember { mutableStateOf<Uri?>(null) }
    var backupPass by remember { mutableStateOf("") }
    val chooseBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoreFrom = uri
            backupPass = ""
            error = null
            step = STEP_BACKUP_PASS
        }
    }

    fun back() {
        step = when {
            step == STEP_BACKUP_PASS -> { restoreFrom = null; 0 }
            step == 2 && restoreFrom != null -> STEP_BACKUP_PASS
            else -> step - 1
        }
        confirm = ""
        error = null
    }
    BackHandler(enabled = step > 0 && !working) { back() }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (step) {
            0 -> {
                Spacer(Modifier.height(24.dp))
                Text("Backchannel", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                Text(Str.t(R.string.private_messages_phone_to_phone), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Point(Str.t(R.string.no_server), Str.t(R.string.messages_go_straight_from_your_phone))
                Point(Str.t(R.string.encrypted_end_to_end), Str.t(R.string.every_message_is_locked_with_the))
                Point(Str.t(R.string.locked_on_this_phone), Str.t(R.string.everything_the_app_keeps_is_encrypted))
                Point(Str.t(R.string.both_phones_must_be_online), Str.t(R.string.with_no_server_a_message_waits))
                Spacer(Modifier.height(8.dp))
                Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) { Text(Str.t(R.string.get_started)) }
                TextButton(
                    onClick = {
                        try { chooseBackup.launch(arrayOf("*/*")) } catch (e: Exception) { error = Str.t(R.string.no_file_manager_was_found_on) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(Str.t(R.string.restore_from_a_backup_file)) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            STEP_BACKUP_PASS -> {
                Header(Str.t(R.string.backup_passphrase), Str.t(R.string.restore_step_1_of_3))
                Text(
                    Str.t(R.string.type_the_passphrase_you_chose_when),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecretField(backupPass, { backupPass = it; error = null }, isPin = false, label = Str.t(R.string.backup_passphrase), isError = error != null, onDone = { if (backupPass.isNotEmpty()) step = 2 })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = { error = null; step = 2 }, enabled = backupPass.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(Str.t(R.string.next)) }
                Text(
                    Str.t(R.string.next_you_choose_a_pin_or),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { back() }) { Text(Str.t(R.string.back)) }
            }

            1 -> {
                Header(Str.t(R.string.your_name), Str.t(R.string.step_1_of_3))
                Text(
                    Str.t(R.string.this_is_what_people_see_when),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(Content.MAX_NAME) },
                    label = { Text(Str.t(R.string.name_optional)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { step = 2 }, modifier = Modifier.fillMaxWidth()) { Text(Str.t(R.string.next)) }
            }

            2 -> {
                Header(Str.t(R.string.choose_your_lock), if (restoreFrom != null) Str.t(R.string.restore_step_2_of_3) else Str.t(R.string.step_2_of_3))
                Text(
                    Str.t(R.string.this_opens_the_app_and_is),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isPin, onClick = { isPin = true; secret = "" }, label = { Label(Str.t(R.string.pin)) })
                    FilterChip(selected = !isPin, onClick = { isPin = false; secret = "" }, label = { Label(Str.t(R.string.passphrase)) })
                }
                Text(
                    if (isPin) {
                        Str.t(R.string.pin_digits_only_6_or_more)
                    } else {
                        Str.t(R.string.passphrase_letters_numbers_anything_slower_to)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val rating = if (isPin) Strength.ratePin(secret) else Strength.ratePassphrase(secret)
                val acceptable = rating.level >= Strength.Level.FAIR
                SecretField(secret, { secret = it }, isPin, if (isPin) Str.t(R.string.pin) else Str.t(R.string.passphrase), onDone = { if (acceptable) step = 3 })
                if (secret.isNotEmpty()) StrengthMeter(rating)
                Button(onClick = { confirm = ""; error = null; step = 3 }, enabled = acceptable, modifier = Modifier.fillMaxWidth()) { Text(Str.t(R.string.next)) }
            }

            else -> {
                Header(Str.t(R.string.type_it_again), if (restoreFrom != null) Str.t(R.string.restore_step_3_of_3) else Str.t(R.string.step_3_of_3))
                Text(
                    if (isPin) Str.t(R.string.there_is_no_reset_and_no)
                    else Str.t(R.string.there_is_no_reset_and_no_2),
                    color = MaterialTheme.colorScheme.error,
                )
                fun finish() {
                    if (working) return
                    if (confirm != secret) {
                        error = Str.t(R.string.that_doesnt_match_try_again_or)
                        return
                    }
                    working = true
                    error = null
                    val backup = restoreFrom
                    scope.launch {
                        var wrongBackupPass = false
                        val failure = withContext(Dispatchers.Default) {
                            val lockType = if (isPin) Vault.LOCK_PIN else Vault.LOCK_PASSPHRASE
                            try {
                                if (backup == null) {
                                    Runtime.setUp(secret.toCharArray(), lockType, name.trim())
                                } else {
                                    val file = context.contentResolver.openInputStream(backup) ?: throw java.io.IOException(Str.t(R.string.that_file_could_not_be_opened))
                                    Runtime.restore(file, backupPass.toCharArray(), secret.toCharArray(), lockType)
                                }
                                null
                            } catch (e: WrongSecretException) {
                                wrongBackupPass = true
                                e.message?.let { Words.show(it) } ?: Str.t(R.string.wrong_backup_passphrase)
                            } catch (e: Exception) {
                                Words.why(e)
                            }
                        }
                        working = false
                        if (wrongBackupPass) {
                            // Nothing on this phone was changed. Go back and let them try the passphrase again.
                            error = failure
                            confirm = ""
                            step = STEP_BACKUP_PASS
                        } else if (failure != null) {
                            error = if (backup == null) Str.f(R.string.setup_failed, failure) else Str.f(R.string.the_backup_could_not_be_restored, failure)
                        }
                    }
                }
                SecretField(confirm, { confirm = it; error = null }, isPin, if (isPin) Str.t(R.string.pin_again) else Str.t(R.string.passphrase_again), enabled = !working, isError = error != null, onDone = { finish() })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (working) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Text(if (restoreFrom != null) Str.t(R.string.restoring_your_backup) else Str.t(R.string.creating_your_keys))
                    }
                } else {
                    Button(onClick = { finish() }, enabled = confirm.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(Str.t(R.string.finish)) }
                    TextButton(onClick = { back() }) { Text(Str.t(R.string.back)) }
                }
            }
        }
    }
}

private const val STEP_BACKUP_PASS = 10

@Composable
private fun Header(title: String, step: String) {
    Column {
        Spacer(Modifier.height(16.dp))
        Text(step, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Point(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
