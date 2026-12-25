package uk.jj.backchannel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as RoboConfig
import uk.jj.backchannel.core.Contact
import uk.jj.backchannel.core.Strength
import uk.jj.backchannel.ui.Words
import uk.jj.backchannel.ui.shownName
import uk.jj.backchannel.ui.timerLabel
import java.io.IOException

/** The messages written below the screens must read the same in English and be put into every other language. */
@RunWith(RobolectricTestRunner::class)
@RoboConfig(sdk = [34], application = Application::class)
class WordsTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val messages = listOf(
        "Tor is not connected yet. Try again once it says Online.",
        "Could not reach torusapps.com over Tor. Try again later.",
        "Could not start Tor. Trying again automatically, or tap Retry now.",
        "This phone's clock looks wrong. Tor needs the right date and time.",
        "That is not a Backchannel backup file.", "The backup file is damaged.", "The backup file is empty.", "The backup file is cut short.",
        "Wrong passphrase, or the backup file is damaged.", "This backup is in a format this version cannot read.",
        "This backup was made by a newer version of Backchannel. Update the app first.",
        "The backup file does not match this version of Backchannel.", "That is your own code.", "That is too large to send.",
        "That is your duress PIN. Choose something different.", "The duress PIN must be different from your real one.",
    )

    private val secrets = listOf("1", "123456", "010190", "839471", "8394716", "83947162", "839471625", "8394716253", "83947162538", "839471625384", "8394716253841", "83947162538417", "839471625384170", "8394716253841702")
    private val phrases = listOf("abc", "password", "gate7blue", "correct horse", "correct horse battery", "correct horse battery staple")

    @Before fun setUp() = Str.init(app)

    @After fun tearDown() = Str.choose("")

    private fun ratings() = secrets.map { Strength.ratePin(it) } + phrases.map { Strength.ratePassphrase(it) }

    @Test fun englishIsUntouched() {
        for (m in messages + ratings().map { it.note } + ratings().map { it.level.label }) assertEquals(m, Words.show(m))
        assertEquals("1 week", timerLabel(7 * 86_400))
        assertEquals("4 weeks", timerLabel(28 * 86_400))
        assertEquals("5 minutes", timerLabel(300))
        assertEquals("90 seconds", timerLabel(90))
        assertEquals("Off", timerLabel(0))
        assertEquals("disk said no", Words.why(IOException("disk said no")))
        assertEquals("IOException", Words.why(IOException()))
    }

    @Test fun everyMessageIsPutIntoEveryLanguage() {
        for ((tag, _) in Str.LANGUAGES) if (tag != "en") {
            Str.choose(tag)
            for (m in messages + ratings().map { it.note } + ratings().map { it.level.label }) assertNotEquals("$tag: $m", m, Words.show(m))
        }
    }

    @Test fun aContactWithNoNameYetIsShownInTheLanguageInUse() {
        fun contact(name: String, own: Boolean) = Contact(1, "a", name, own, Contact.ACTIVE, null, null, 0, 0, 0)
        Str.choose("de")
        assertEquals("Neuer Kontakt", contact("New contact", false).shownName)
        assertEquals("New contact", contact("New contact", true).shownName)
        assertEquals("Dave", contact("Dave", false).shownName)
    }
}
