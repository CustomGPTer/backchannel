package uk.jj.backchannel.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import uk.jj.backchannel.R
import uk.jj.backchannel.Runtime
import uk.jj.backchannel.Str

class MainActivity : ComponentActivity() {
    companion object { @JvmStatic var openingOff = false }
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        Str.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Blocks screenshots, screen recording and the preview in the recent-apps list.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        Prefs.load(this)
        // Keep chat state in memory across configuration changes. Never put drafts in a Bundle.
        val session = ViewModelProvider(this)[MainState::class.java]
        setContent {
            val mode by Prefs.theme.collectAsState()
            val dark = isDark(mode)
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BackchannelTheme(dark) {
                Root(session)
                var opening by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(savedInstanceState == null && !openingOff) }
                if (opening) OpeningScreen(
                    name = "Backchannel",
                    tagline = Str.t(R.string.private_messages_over_tor),
                    background = androidx.compose.ui.graphics.Color(0xFF0B1113),
                    ink = androidx.compose.ui.graphics.Color(0xFFE3EAEA),
                    accent = androidx.compose.ui.graphics.Color(0xFF5EEAD4),
                    iconBackground = androidx.compose.ui.graphics.Color(0xFF0F2A2C),
                    onFinished = { opening = false },
                )
            }
        }
    }
}

@Composable
private fun Root(session: MainState) {
    val phase by Runtime.phase.collectAsState()
    val locked by Runtime.screensLocked.collectAsState()
    LaunchedEffect(locked, phase) {
        if (locked || phase != Runtime.Phase.OPEN) {
            session.reset()
            Pictures.clear()
            uk.jj.backchannel.media.VoicePlayer.stop()
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            phase == Runtime.Phase.SETUP -> SetupFlow()
            phase == Runtime.Phase.SEALED || locked -> UnlockScreen()
            else -> MainScreens(session)
        }
    }
}

internal sealed interface Screen {
    data object Home : Screen
    data object Add : Screen
    data object Settings : Screen
    data object Lock : Screen
    data object Backup : Screen
    data class Chat(val contactId: Long) : Screen
}

class MainState : ViewModel() {
    internal val route = mutableStateOf<Screen>(Screen.Home)
    internal val editor = ChatEditor()
    internal fun reset() {
        editor.clear()
        route.value = Screen.Home
    }
    override fun onCleared() { reset() }
}

@Composable
private fun MainScreens(session: MainState) {
    var screen by session.route
    val context = LocalContext.current

    // Ask once for permission to show the "New message" notification.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = screen != Screen.Home) {
        if (screen is Screen.Chat) session.editor.clear()
        screen = if (screen == Screen.Lock || screen == Screen.Backup) Screen.Settings else Screen.Home
    }

    when (val s = screen) {
        Screen.Home -> HomeScreen(
            onOpenChat = { screen = Screen.Chat(it) },
            onAdd = { screen = Screen.Add },
            onSettings = { screen = Screen.Settings },
        )
        Screen.Add -> AddContactScreen(
            onBack = { screen = Screen.Home },
            onAdded = { screen = Screen.Chat(it) },
        )
        Screen.Settings -> SettingsScreen(
            onBack = { screen = Screen.Home },
            onLock = { screen = Screen.Lock },
            onBackup = { screen = Screen.Backup },
        )
        Screen.Lock -> LockSettingsScreen(onBack = { screen = Screen.Settings })
        Screen.Backup -> BackupScreen(onBack = { screen = Screen.Settings })
        is Screen.Chat -> ChatScreen(contactId = s.contactId, onBack = { session.reset() }, editor = session.editor)
    }
}
