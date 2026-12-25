package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.backchannel.Config
import uk.jj.backchannel.Fingerprint
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Strength
import uk.jj.backchannel.core.WrongSecretException
import uk.jj.backchannel.vault.Vault

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentIsPin by remember { mutableStateOf(Runtime.vault().lockType() == Vault.LOCK_PIN) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Str.t(R.string.lock), fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Str.t(R.string.back)) } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------------------------------------------------------- how strong is each kind
            Heading(Str.t(R.string.how_strong_each_lock_is))
            Text(
                if (currentIsPin) Str.t(R.string.you_are_using_a_pin_whichever)
                else Str.t(R.string.you_are_using_a_passphrase_whichever),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StrengthRow(Str.t(R.string.pin_6_digits), Str.t(R.string.fair), 0.4f, Str.t(R.string.t_1_million_possibilities_fine_against_someone))
            StrengthRow(Str.t(R.string.pin_7_or_8_digits), Str.t(R.string.good), 0.6f, Str.t(R.string.t_10_to_100_million_possibilities))
            StrengthRow(Str.t(R.string.pin_9_digits_or_more), Str.t(R.string.strong), 0.8f, Str.t(R.string.a_billion_or_more_possibilities))
            StrengthRow(Str.t(R.string.passphrase_four_or_five_words), Str.t(R.string.very_strong), 1f, Str.t(R.string.out_of_reach_of_guessing_even))
            StrengthRow(
                Str.t(R.string.fingerprint_as_well), Str.t(R.string.speed_not_strength), 0f,
                if (currentIsPin) Str.t(R.string.opens_the_screens_while_the_app)
                else Str.t(R.string.opens_the_screens_while_the_app_2),
            )

            // ---------------------------------------------------------------- fingerprint
            HorizontalDivider()
            Heading(Str.t(R.string.fingerprint))
            val hasSensor = remember { Fingerprint.available(context) }
            var fingerprintOn by remember { mutableStateOf(Config.fingerprint(context)) }
            var fingerprintNote by remember { mutableStateOf<String?>(null) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (hasSensor) Str.t(R.string.open_the_screens_with_a_fingerprint) else Str.t(R.string.no_fingerprint_is_set_up_on),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = fingerprintOn && hasSensor,
                    enabled = hasSensor,
                    onCheckedChange = { wanted ->
                        fingerprintNote = null
                        if (!wanted) {
                            Config.setFingerprint(context, false)
                            fingerprintOn = false
                        } else {
                            // Turning it on needs a successful scan, so it can only be enabled by a finger the phone already knows.
                            Fingerprint.ask(
                                context, Str.t(R.string.turn_on_fingerprint_unlock), Str.t(R.string.cancel),
                                onSuccess = { Config.setFingerprint(context, true); fingerprintOn = true },
                                onCancelled = { why -> fingerprintNote = why },
                            )
                        }
                    },
                )
            }
            fingerprintNote?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            // ---------------------------------------------------------------- auto-lock
            HorizontalDivider()
            Heading(Str.t(R.string.lock_the_screens))
            Text(if (currentIsPin) Str.t(R.string.how_long_the_app_can_be) else Str.t(R.string.how_long_the_app_can_be_2), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            var lockAfter by remember { mutableLongStateOf(Config.lockAfterMs(context)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((label, ms) in listOf(Str.t(R.string.straight_away) to 0L, Str.t(R.string.t_1_minute) to 60_000L, Str.t(R.string.t_5_minutes) to 300_000L)) {
                    FilterChip(selected = lockAfter == ms, onClick = { Config.setLockAfterMs(context, ms); lockAfter = ms }, label = { Label(label) })
                }
            }
            OutlinedButton(onClick = { Runtime.lockScreens() }) { Text(Str.t(R.string.lock_now)) }

            // ---------------------------------------------------------------- change PIN / passphrase
            HorizontalDivider()
            Heading(if (currentIsPin) Str.t(R.string.change_your_pin) else Str.t(R.string.change_your_passphrase))
            var old by remember { mutableStateOf("") }
            var newIsPin by remember { mutableStateOf(currentIsPin) }
            var new by remember { mutableStateOf("") }
            var again by remember { mutableStateOf("") }
            var changeBusy by remember { mutableStateOf(false) }
            var changeNote by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
            SecretField(old, { old = it; changeNote = null }, currentIsPin, if (currentIsPin) Str.t(R.string.current_pin) else Str.t(R.string.current_passphrase), enabled = !changeBusy, imeAction = ImeAction.Next)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(enabled = !changeBusy, selected = newIsPin, onClick = { newIsPin = true; new = ""; again = "" }, label = { Label(Str.t(R.string.new_pin)) })
                FilterChip(enabled = !changeBusy, selected = !newIsPin, onClick = { newIsPin = false; new = ""; again = "" }, label = { Label(Str.t(R.string.new_passphrase)) })
            }
            val rating = if (newIsPin) Strength.ratePin(new) else Strength.ratePassphrase(new)
            SecretField(new, { new = it; changeNote = null }, newIsPin, if (newIsPin) Str.t(R.string.new_pin) else Str.t(R.string.new_passphrase), enabled = !changeBusy, imeAction = ImeAction.Next)
            if (new.isNotEmpty()) StrengthMeter(rating)
            SecretField(again, { again = it; changeNote = null }, newIsPin, Str.t(R.string.new_one_again), enabled = !changeBusy)
            Busy(changeBusy, Str.t(R.string.changing)) {
                Button(
                    enabled = old.isNotEmpty() && rating.level >= Strength.Level.FAIR && again.isNotEmpty(),
                    onClick = {
                        if (new != again) {
                            changeNote = false to Str.t(R.string.the_two_new_entries_dont_match)
                            return@Button
                        }
                        changeBusy = true
                        scope.launch {
                            changeNote = withContext(Dispatchers.Default) {
                                try {
                                    Runtime.changeSecret(old.toCharArray(), new.toCharArray(), if (newIsPin) Vault.LOCK_PIN else Vault.LOCK_PASSPHRASE)
                                    true to Str.t(R.string.changed_use_the_new_one_from)
                                } catch (_: WrongSecretException) {
                                    false to (if (currentIsPin) Str.t(R.string.the_current_pin_is_wrong) else Str.t(R.string.the_current_passphrase_is_wrong))
                                } catch (e: IllegalArgumentException) {
                                    false to (e.message?.let { Words.show(it) } ?: Str.t(R.string.that_cant_be_used))
                                } catch (e: Exception) {
                                    false to Str.f(R.string.could_not_change_it, Words.why(e))
                                }
                            }
                            changeBusy = false
                            if (changeNote?.first == true) {
                                currentIsPin = newIsPin
                                old = ""
                                new = ""
                                again = ""
                            }
                        }
                    },
                ) { Text(Str.t(R.string.change)) }
            }
            Note(changeNote)

            // ---------------------------------------------------------------- duress PIN
            HorizontalDivider()
            Heading(Str.t(R.string.duress_pin))
            Text(
                if (currentIsPin) Str.t(R.string.a_second_pin_for_when_you)
                else Str.t(R.string.a_second_passphrase_for_when_you),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var duressSet by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { duressSet = withContext(Dispatchers.IO) { Runtime.hasDuress() } }
            Text(if (!duressSet) Str.t(R.string.none_set) else if (currentIsPin) Str.t(R.string.a_duress_pin_is_set) else Str.t(R.string.a_duress_passphrase_is_set), fontWeight = FontWeight.SemiBold)
            var dCurrent by remember(currentIsPin) { mutableStateOf("") }
            var dNew by remember(currentIsPin) { mutableStateOf("") }
            var dAgain by remember(currentIsPin) { mutableStateOf("") }
            var dBusy by remember { mutableStateOf(false) }
            var dNote by remember(currentIsPin) { mutableStateOf<Pair<Boolean, String>?>(null) }
            SecretField(dCurrent, { dCurrent = it; dNote = null }, currentIsPin, if (currentIsPin) Str.t(R.string.your_real_pin) else Str.t(R.string.your_real_passphrase), enabled = !dBusy, imeAction = ImeAction.Next)
            SecretField(dNew, { dNew = it; dNote = null }, currentIsPin, if (currentIsPin) Str.t(R.string.duress_pin) else Str.t(R.string.duress_passphrase), enabled = !dBusy, imeAction = ImeAction.Next)
            SecretField(dAgain, { dAgain = it; dNote = null }, currentIsPin, Str.t(R.string.duress_one_again), enabled = !dBusy)
            fun saveDuress(remove: Boolean) {
                if (!remove) {
                    val minimum = if (currentIsPin) Strength.MIN_PIN else Strength.MIN_PASSPHRASE
                    if (dNew.length < minimum) { dNote = false to (if (currentIsPin) Str.f(R.string.use_at_least_digits, Strength.MIN_PIN) else Str.f(R.string.use_at_least_characters, Strength.MIN_PASSPHRASE)); return }
                    if (dNew != dAgain) { dNote = false to Str.t(R.string.the_two_duress_entries_dont_match); return }
                }
                dBusy = true
                scope.launch {
                    dNote = withContext(Dispatchers.Default) {
                        try {
                            Runtime.setDuress(dCurrent.toCharArray(), if (remove) null else dNew.toCharArray())
                            true to if (remove) (if (currentIsPin) Str.t(R.string.duress_pin_removed) else Str.t(R.string.duress_passphrase_removed)) else Str.t(R.string.set_remember_typing_it_at_the)
                        } catch (_: WrongSecretException) {
                            false to (if (currentIsPin) Str.t(R.string.your_real_pin_is_wrong) else Str.t(R.string.your_real_passphrase_is_wrong))
                        } catch (e: IllegalArgumentException) {
                            false to (e.message?.let { Words.show(it) } ?: Str.t(R.string.that_cant_be_used))
                        } catch (e: Exception) {
                            false to Str.f(R.string.could_not_save_it, Words.why(e))
                        }
                    }
                    dBusy = false
                    if (dNote?.first == true) {
                        duressSet = !remove
                        dCurrent = ""; dNew = ""; dAgain = ""
                    }
                }
            }
            Busy(dBusy, Str.t(R.string.saving)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { saveDuress(remove = false) }, enabled = dCurrent.isNotEmpty() && dNew.isNotEmpty() && dAgain.isNotEmpty()) {
                        Text(if (duressSet) Str.t(R.string.replace) else if (currentIsPin) Str.t(R.string.set_duress_pin) else Str.t(R.string.set_duress_passphrase))
                    }
                    if (duressSet) OutlinedButton(onClick = { saveDuress(remove = true) }, enabled = dCurrent.isNotEmpty()) { Text(Str.t(R.string.remove)) }
                }
            }
            Note(dNote)
        }
    }
}

@Composable
internal fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun Note(note: Pair<Boolean, String>?) {
    if (note == null) return
    Text(note.second, color = if (note.first) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Busy(busy: Boolean, label: String, content: @Composable () -> Unit) {
    if (busy) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Text(label)
        }
    } else {
        content()
    }
}

@Composable
private fun StrengthRow(title: String, rating: String, fraction: Float, note: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                val colour = when {
                    fraction == 0f -> MaterialTheme.colorScheme.onSurfaceVariant
                    fraction <= 0.4f -> fairColour()
                    else -> MaterialTheme.colorScheme.primary
                }
                Text(rating, style = MaterialTheme.typography.labelLarge, color = colour)
            }
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
