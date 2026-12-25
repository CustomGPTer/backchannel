package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.jj.backchannel.BuildConfig
import uk.jj.backchannel.Config
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.core.Content
import uk.jj.backchannel.core.Updates

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onLock: () -> Unit = {}, onBackup: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by Prefs.theme.collectAsState()
    val tor by Runtime.tor.collectAsState()
    val update by Runtime.update.collectAsState()
    var name by remember { mutableStateOf("") }
    var savedName by remember { mutableStateOf("") }
    var battery by remember { mutableStateOf(batteryUnrestricted(context)) }
    var autoCheck by remember { mutableStateOf(Config.autoUpdateCheck(context)) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val n = withContext(Dispatchers.IO) { Runtime.node?.profileName ?: "" }
        name = n
        savedName = n
    }
    LifecycleResumeEffect(Unit) {
        battery = batteryUnrestricted(context)
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Str.t(R.string.settings), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Str.t(R.string.back)) }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Heading(Str.t(R.string.security))
            LinkRow(Str.t(R.string.lock), Str.t(R.string.pin_or_passphrase_fingerprint_auto_lock), onLock)
            LinkRow(Str.t(R.string.backup), Str.t(R.string.save_everything_to_one_encrypted_file), onBackup)

            HorizontalDivider()
            Heading(Str.t(R.string.your_name))
            Text(Str.t(R.string.shown_to_people_you_add_from), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(Content.MAX_NAME) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    Runtime.node?.profileName = name
                    savedName = name
                },
                enabled = name != savedName,
            ) { Text(Str.t(R.string.save_name)) }

            HorizontalDivider()
            Heading(Str.t(R.string.appearance))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = theme == Prefs.THEME_DARK, onClick = { Prefs.setTheme(context, Prefs.THEME_DARK) }, label = { Label(Str.t(R.string.dark)) })
                FilterChip(selected = theme == Prefs.THEME_LIGHT, onClick = { Prefs.setTheme(context, Prefs.THEME_LIGHT) }, label = { Label(Str.t(R.string.light)) })
                FilterChip(selected = theme == Prefs.THEME_SYSTEM, onClick = { Prefs.setTheme(context, Prefs.THEME_SYSTEM) }, label = { Label(Str.t(R.string.same_as_phone)) })
            }

            LanguageRow()

            HorizontalDivider()
            Heading(Str.t(R.string.running_in_the_background))
            Text(
                if (battery) {
                    Str.t(R.string.allowed_android_will_leave_backchannel_running)
                } else {
                    Str.t(R.string.not_allowed_yet_android_may_put)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            if (!battery) Button(onClick = { askBatteryUnrestricted(context) }) { Text(Str.t(R.string.allow)) }
            Text(
                Str.t(R.string.after_the_phone_restarts_open_backchannel),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )

            HorizontalDivider()
            Heading(Str.t(R.string.connection))
            TorStatusLine(tor)
            if (tor.phase == uk.jj.backchannel.net.TorStatus.Phase.FAILED) {
                Button(onClick = { Runtime.retryNetwork() }) { Text(Str.t(R.string.retry)) }
            }
            tor.error?.let { Text(Words.show(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            HorizontalDivider()
            Heading(Str.t(R.string.updates))
            Text(Str.f(R.string.you_have_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
            val status = when (val u = update) {
                Runtime.Update.Unknown -> null
                Runtime.Update.Checking -> Str.t(R.string.checking_over_tor)
                Runtime.Update.UpToDate -> Str.t(R.string.this_is_the_newest_version)
                Runtime.Update.NothingPublished -> Str.t(R.string.no_version_has_been_published_yet)
                is Runtime.Update.Available -> Str.f(R.string.update_available_version, u.version)
                is Runtime.Update.Failed -> Words.show(u.reason)
            }
            if (status != null) {
                Text(status, fontWeight = if (update is Runtime.Update.Available) FontWeight.SemiBold else FontWeight.Normal)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = update != Runtime.Update.Checking,
                    onClick = { scope.launch(Dispatchers.IO) { Runtime.checkForUpdate() } },
                ) { Label(Str.t(R.string.check_now)) }
                if (update is Runtime.Update.Available) {
                    Button(onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updates.DOWNLOAD_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }) { Label(Str.t(R.string.open_the_backchannel_page)) }
                }
            }
            OutlinedButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(Str.t(R.string.backchannel_download_page), Updates.DOWNLOAD_PAGE))
                copied = true
            }) { Text(if (copied) Str.t(R.string.link_copied) else Str.t(R.string.copy_download_page_link)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Str.t(R.string.check_once_a_day_by_itself), modifier = Modifier.weight(1f))
                Switch(checked = autoCheck, onCheckedChange = { Config.setAutoUpdateCheck(context, it); autoCheck = it })
            }
            Text(
                Str.t(R.string.the_check_reads_the_signed_app),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )

            HorizontalDivider()
            Heading(Str.t(R.string.about))
            Text(Str.f(R.string.backchannel_test_build_stage_3, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
            Text(Str.t(R.string.developed_by_jonathan_jackson), style = MaterialTheme.typography.bodyMedium)
            Text(
                Str.t(R.string.messages_are_encrypted_with_the_signal),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            Text(
                Str.t(R.string.these_links_open_in_your_browser),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            val open: (String) -> Unit = { url ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            }
            LinkRow(Str.t(R.string.website), "torusapps.com/backchannel") { open(Updates.DOWNLOAD_PAGE) }
            LinkRow(Str.t(R.string.source_code), "github.com/CustomGPTer/backchannel (AGPL-3.0)") { open(Updates.SOURCE) }
            LinkRow(Str.t(R.string.more_apps), "torusapps.com") { open(Updates.HOME) }
            LinkRow(Str.t(R.string.privacy_policy), "torusapps.com/privacy") { open(Updates.PRIVACY) }
            LinkRow(Str.t(R.string.email), Updates.EMAIL) { open("mailto:" + Updates.EMAIL) }
        }
    }
}

/** Automatic follows the phone; anything else keeps Backchannel in that language. */
@Composable
private fun LanguageRow() {
    val activity = LocalActivity.current
    var choosing by remember { mutableStateOf(false) }
    val now = Str.language()
    LinkRow(Str.t(R.string.language), Str.name(now)) { choosing = true }
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text(Str.t(R.string.language)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (tag in listOf("") + Str.LANGUAGES.map { it.first }) {
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = tag == now, role = Role.RadioButton, onClick = {
                            choosing = false
                            if (tag != now) {
                                Str.choose(tag)
                                activity?.recreate()
                            }
                        }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = tag == now, onClick = null, modifier = Modifier.padding(8.dp))
                        Text(Str.name(tag))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { choosing = false }) { Text(Str.t(R.string.cancel)) } },
    )
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
