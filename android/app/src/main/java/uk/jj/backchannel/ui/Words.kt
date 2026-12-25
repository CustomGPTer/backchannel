package uk.jj.backchannel.ui

import uk.jj.backchannel.R
import uk.jj.backchannel.Str
import uk.jj.backchannel.core.Contact
import uk.jj.backchannel.core.Node

/**
 * The parts below the screens write their messages in English, where the checks and tests read them.
 * They are put into the language being shown only here, as they reach the screen. In English they come out unchanged.
 */
internal object Words {
    fun show(message: String?): String {
        if (message == null) return ""
        if (Str.english()) return message
        exact[message]?.let { return Str.t(it) }
        for ((pattern, id) in patterns) pattern.matchEntire(message)?.let { return Str.f(id, *it.groupValues.drop(1).toTypedArray()) }
        return message
    }

    /** Why something failed. Android's own error text has no translation, so it stays as it is. */
    fun why(e: Exception): String {
        val message = e.message ?: return e.javaClass.simpleName
        if (!Str.english() && "ENOSPC" in message) return Str.t(R.string.w_no_space)
        return show(message)
    }

    private val patterns = listOf(
        Regex("(\\d+) trillion possible PINs\\.") to R.string.w_trillion_pins,
    )

    private val exact = mapOf(
        "Fair" to R.string.fair,
        "Good" to R.string.good,
        "Strong" to R.string.strong,
        "Very strong" to R.string.very_strong,
        "Weak" to R.string.w_weak,
        "Too short" to R.string.w_too_short,
        "Use at least 6 digits." to R.string.w_use_at_least_6_digits,
        "Use at least 8 characters." to R.string.w_use_at_least_8_characters,
        "This is one of the first PINs anyone would try. Pick something less obvious." to R.string.w_this_is_one_of_the_first,
        "This looks like a date. Birthdays are among the first things people try." to R.string.w_this_looks_like_a_date_birthdays,
        "1 million possible PINs. Fine against someone who picks up your phone, because the app slows down wrong guesses." to R.string.w_1_million_possible_pins_fine_against,
        "10 million possible PINs." to R.string.w_10_million_possible_pins,
        "100 million possible PINs." to R.string.w_100_million_possible_pins,
        "1 billion possible PINs." to R.string.w_1_billion_possible_pins,
        "10 billion possible PINs." to R.string.w_10_billion_possible_pins,
        "100 billion possible PINs." to R.string.w_100_billion_possible_pins,
        "1 trillion possible PINs." to R.string.w_1_trillion_possible_pins,
        "10 trillion possible PINs." to R.string.w_10_trillion_possible_pins,
        "100 trillion possible PINs." to R.string.w_100_trillion_possible_pins,
        "Too easy to guess. Use several unrelated words." to R.string.w_too_easy_to_guess_use_several,
        "Out of reach of guessing, even with the phone taken apart." to R.string.w_out_of_reach_of_guessing_even,
        "Very hard to guess." to R.string.w_very_hard_to_guess,
        "Hard to guess. Longer is stronger: four or five unrelated words is ideal." to R.string.w_hard_to_guess_longer_is_stronger,
        "Better than a short PIN. Longer is stronger." to R.string.w_better_than_a_short_pin_longer,
        "Backchannel is locked." to R.string.w_backchannel_is_locked,
        "Tor is not connected yet. Try again once it says Online." to R.string.w_tor_is_not_connected_yet_try,
        "Could not reach torusapps.com over Tor. Try again later." to R.string.w_could_not_reach_torusapps_com_over,
        "Could not start Tor. Trying again automatically, or tap Retry now." to R.string.w_could_not_start_tor_trying_again,
        "This phone's clock looks wrong. Tor needs the right date and time." to R.string.w_this_phones_clock_looks_wrong_tor,
        "That is not a Backchannel backup file." to R.string.w_that_is_not_a_backchannel_backup,
        "The backup file is damaged." to R.string.w_the_backup_file_is_damaged,
        "The backup file is empty." to R.string.w_the_backup_file_is_empty,
        "The backup file is cut short." to R.string.w_the_backup_file_is_cut_short,
        "Wrong passphrase, or the backup file is damaged." to R.string.w_wrong_passphrase_or_the_backup_file,
        "This backup is in a format this version cannot read." to R.string.w_this_backup_is_in_a_format,
        "This backup was made by a newer version of Backchannel. Update the app first." to R.string.w_this_backup_was_made_by_a,
        "The backup file does not match this version of Backchannel." to R.string.w_the_backup_file_does_not_match,
        "That is your own code." to R.string.that_is_your_own_code,
        "That is too large to send." to R.string.w_that_is_too_large_to_send,
        "That file could not be opened." to R.string.that_file_could_not_be_opened,
        "could not open that location" to R.string.could_not_open_that_location,
        "this phone's secure key is missing or damaged" to R.string.w_this_phones_secure_key_is_missing,
        "vault damaged" to R.string.w_vault_damaged,
        "could not save the vault" to R.string.w_could_not_save_the_vault,
        "not a vault file" to R.string.w_not_a_vault_file,
        "hardware key missing" to R.string.hardware_key_missing,
        "That is your duress PIN. Choose something different." to R.string.w_that_is_your_duress_pin_choose,
        "The duress PIN must be different from your real one." to R.string.w_the_duress_pin_must_be_different,
    )
}

/** The name to show. A contact with no name yet is stored as "New contact", which is shown in the language in use. */
internal val Contact.shownName: String
    get() = if (customName || name != Node.DEFAULT_NAME) name else Str.t(R.string.new_contact)
