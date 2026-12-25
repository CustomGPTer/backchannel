package uk.jj.backchannel

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/** On-screen text, read from res/values/strings.xml in the phone's language or the one chosen in the app. */
object Str {
    // Kept with the theme, so the duress wipe clears it with everything else.
    private const val PREFS = "ui"
    private const val KEY = "app_language"
    @Volatile private lateinit var app: Context
    @Volatile private var fixed: Pair<String, Context>? = null
    @Volatile private var shown = ""

    /** Goes up by one whenever the language being shown changes, so the permanent notification is written again. */
    val changes = MutableStateFlow(0)

    /** Languages the app has text for, in the order shown, with each name in its own language. Keep res/xml/locales_config.xml in step. */
    val LANGUAGES = listOf(
        "en" to "English", "zh-CN" to "简体中文", "de" to "Deutsch", "es" to "Español", "fr" to "Français",
        "pt-BR" to "Português (Brasil)", "ru" to "Русский", "hi" to "हिन्दी",
    )

    fun init(context: Context) {
        app = context.applicationContext ?: context
        shown = t(R.string.language_code)
    }

    fun t(id: Int): String = context().getString(id)

    fun f(id: Int, vararg args: Any): String = context().getString(id, *args)

    /** Counted text, with the right plural form for the language. Outside English the number and its word stay on one line. */
    fun n(id: Int, count: Int): String = context().resources.getQuantityString(id, count, count.toString())
        .let { if (english()) it else it.replace(' ', '\u00a0') }

    /** The in-app choice: "" follows the phone (and Android's App languages); a tag from LANGUAGES fixes the language. */
    fun language(): String = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        .takeIf { tag -> LANGUAGES.any { it.first == tag } }.orEmpty()

    fun choose(tag: String) {
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
        reworded()
    }

    /** Call when the phone's language may have changed: notification names and text are written in the new one. */
    fun reworded() {
        val now = t(R.string.language_code)
        if (now == shown) return
        shown = now
        Notify.createChannels(app)
        changes.update { it + 1 }
    }

    /** The name shown in Settings, written in its own language. */
    fun name(tag: String): String = LANGUAGES.firstOrNull { it.first == tag }?.second ?: t(R.string.language_automatic)

    fun english() = t(R.string.language_code) == "en"

    /** For the days and dates beside messages. In English, or where the phone already uses the language, the phone's own style is kept. */
    fun dates(): Locale {
        val phone = Locale.getDefault(Locale.Category.FORMAT)
        val shown = Locale.forLanguageTag(t(R.string.language_code))
        return if (phone.language == shown.language || language().isEmpty() && shown.language == "en") phone else if (shown.language == "en") Locale.UK else shown
    }

    /** Call from attachBaseContext so a screen and its dialogs use the chosen language. */
    fun apply(activity: Activity) {
        val tag = language()
        if (tag.isNotEmpty()) activity.applyOverrideConfiguration(only(tag))
    }

    private fun only(tag: String) = Configuration().apply { setLocales(LocaleList.forLanguageTags(tag)) }

    /** The app's context in the language being shown. */
    private fun context(): Context {
        val tag = language()
        if (tag.isEmpty()) return app
        fixed?.let { if (it.first == tag) return it.second }
        return app.createConfigurationContext(only(tag)).also { fixed = tag to it }
    }
}
