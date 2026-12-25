package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import uk.jj.backchannel.core.Strength
import uk.jj.backchannel.net.TorStatus
import android.content.Context
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/**
 * A button or tab name. A longer word in another language gets slightly smaller letters instead of being split.
 * English is always drawn as designed.
 */
@Composable
internal fun Label(
    text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, fontWeight: FontWeight? = null, maxLines: Int = Int.MAX_VALUE,
) {
    if (Str.english()) {
        Text(text, modifier, fontWeight = fontWeight, style = style, maxLines = maxLines)
        return
    }
    val full = style.merge(TextStyle(fontWeight = fontWeight))
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val fitted = remember(text, full, width, measurer) {
            generateSequence(1f) { it - 0.05f }.takeWhile { it > 0.65f }.map { full.copy(fontSize = full.fontSize * it) }.let { sizes ->
                sizes.firstOrNull { s ->
                    measurer.measure(text, s, maxLines = maxLines, constraints = Constraints(maxWidth = width)).let { !it.hasVisualOverflow && !splitsAWord(it) }
                } ?: sizes.last()
            }
        }
        Text(text, maxLines = maxLines, style = fitted)
    }
}

private fun splitsAWord(r: TextLayoutResult): Boolean {
    val t = r.layoutInput.text.text
    return (0 until r.lineCount - 1).any { i -> val e = r.getLineEnd(i); e in 1 until t.length && inWord(t[e - 1]) && inWord(t[e]) }
}

/** Letters, digits and the vowel signs Hindi writes around them. Chinese may break anywhere. */
private fun inWord(c: Char) = !Character.isIdeographic(c.code) &&
    (c.isLetterOrDigit() || Character.getType(c) == Character.NON_SPACING_MARK.toInt() || Character.getType(c) == Character.COMBINING_SPACING_MARK.toInt())

/** A field for a PIN (number pad) or a passphrase (full keyboard). Never shows what is typed. */
@Composable
fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    isPin: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValueChange(if (isPin) v.filter { it.isDigit() }.take(32) else v.take(128)) },
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password,
            imeAction = imeAction,
        ),
        // Preserve normal Next focus traversal and the default Done keyboard dismissal.
        keyboardActions = if (onDone == null) androidx.compose.foundation.text.KeyboardActions.Default
            else androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun fairColour() =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.45f) Color(0xFF805000) else Color(0xFFE0A030)

@Composable
fun StrengthMeter(rating: Strength.Rating) {
    val colour = when (rating.level) {
        Strength.Level.TOO_SHORT, Strength.Level.WEAK -> MaterialTheme.colorScheme.error
        Strength.Level.FAIR -> fairColour()
        else -> MaterialTheme.colorScheme.primary
    }
    Column(Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { rating.fraction },
            color = colour,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
        )
        Spacer(Modifier.height(6.dp))
        Text(Str.f(R.string.strength, Words.show(rating.level.label)), style = MaterialTheme.typography.labelLarge, color = colour)
        Text(Words.show(rating.note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun TorStatusLine(status: TorStatus, modifier: Modifier = Modifier) {
    val (text, colour) = when (status.phase) {
        TorStatus.Phase.ONLINE ->
            if (status.reachable) Str.t(R.string.online) to Color(0xFF34D399)
            else Str.t(R.string.online_announcing_your_address) to Color(0xFFE0A030)
        TorStatus.Phase.CONNECTING -> Str.f(R.string.connecting_to_tor_2, status.percent) to Color(0xFFE0A030)
        TorStatus.Phase.STARTING, TorStatus.Phase.OFF -> Str.t(R.string.starting) to Color(0xFFE0A030)
        TorStatus.Phase.NO_INTERNET -> Str.t(R.string.no_internet_connection) to MaterialTheme.colorScheme.error
        TorStatus.Phase.FAILED -> Str.t(R.string.tor_could_not_start_2) to MaterialTheme.colorScheme.error
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(colour))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "14:05" today, "Mon 14:05" this week, otherwise the date. */
fun shortTime(context: Context, ms: Long): String {
    if (ms <= 0) return ""
    val then = Calendar.getInstance().apply { timeInMillis = ms }
    val now = Calendar.getInstance()
    // Follows the phone's own 12 or 24 hour setting.
    val time = android.text.format.DateFormat.getTimeFormat(context).format(Date(ms))
    val sameDay = then.get(Calendar.YEAR) == now.get(Calendar.YEAR) && then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return time
    val days = (now.timeInMillis - ms) / 86_400_000L
    return if (days < 6) {
        "${SimpleDateFormat("EEE", Str.dates()).format(then.time)} $time"
    } else {
        DateFormat.getDateInstance(DateFormat.SHORT, Str.dates()).format(Date(ms))
    }
}

/** The choices offered for a chat's disappearing-message timer, in seconds. */
val TIMER_CHOICES = listOf(0, 5 * 60, 60 * 60, 8 * 60 * 60, 24 * 60 * 60, 7 * 24 * 60 * 60, 28 * 24 * 60 * 60)

fun timerLabel(seconds: Int): String {
    return when {
        seconds <= 0 -> Str.t(R.string.off)
        seconds % (7 * 86_400) == 0 -> Str.n(R.plurals.weeks, seconds / (7 * 86_400))
        seconds % 86_400 == 0 -> Str.n(R.plurals.days, seconds / 86_400)
        seconds % 3_600 == 0 -> Str.n(R.plurals.hours, seconds / 3_600)
        seconds % 60 == 0 -> Str.n(R.plurals.minutes, seconds / 60)
        else -> Str.n(R.plurals.seconds, seconds)
    }
}

fun clock(ms: Long): String {
    val s = (ms / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

/** Decoded pictures kept ready for the screen. Emptied whenever the screens lock. */
object Pictures {
    private val cache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(40)

    fun get(key: String): androidx.compose.ui.graphics.ImageBitmap? = cache.get(key)

    fun put(key: String, image: androidx.compose.ui.graphics.ImageBitmap) {
        cache.put(key, image)
    }

    fun remove(key: String) { cache.remove(key) }
    fun clear() = cache.evictAll()
}

/** A contact's picture from the address book if there is one, otherwise their initial. */
@Composable
fun Avatar(name: String, photo: ByteArray?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val image = androidx.compose.runtime.remember(photo) {
        photo?.let { bytes ->
            try {
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image, contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Text(
                name.trim().take(1).uppercase().ifEmpty { "?" },
                style = if (size >= 40.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
