package uk.jj.backchannel.core

/** Keep the protocol's UTF-16 limit without cutting a surrogate pair in half. */
internal fun String.completePrefix(limit: Int): String {
    if (length <= limit) return this
    return substring(0, if (this[limit - 1].isHighSurrogate() && this[limit].isLowSurrogate()) limit - 1 else limit)
}

internal fun String.messageParts(): Sequence<String> = sequence {
    var start = 0
    while (start < length) {
        var end = minOf(length, start + Content.MAX_TEXT)
        if (end < length && this@messageParts[end - 1].isHighSurrogate() && this@messageParts[end].isLowSurrogate()) end--
        yield(substring(start, end))
        start = end
    }
}

// Lamport counter per conversation. Equal concurrent revisions converge on the shorter
// non-zero lifetime regardless of which message came first. No device clocks involved.
internal fun nextTimerRevision(previous: Long) = (previous + 1).coerceAtMost(Long.MAX_VALUE / 2)

internal fun Storage.applyTimer(
    contactId: Long, seconds: Int, revision: Long, explicit: Boolean, at: Long,
) {
    val current = contactById(contactId) ?: return
    val effective = when {
        // Old peers do not include revision numbers. Honour their explicit changes, but
        // never roll back a chosen setting because an older unversioned text arrived.
        revision == 0L && explicit -> {
            if (seconds == current.timerS) return
            nextTimerRevision(current.timerRevision)
        }
        revision == 0L && current.timerRevision == 0L && current.timerS == 0 && seconds > 0 -> 1L
        revision > current.timerRevision -> revision
        revision > 0 && revision == current.timerRevision && seconds > 0 &&
            (current.timerS == 0 || seconds < current.timerS) -> revision
        else -> return
    }
    contactSetTimer(contactId, seconds, effective)
    if (current.timerS != seconds) {
        messageInsert(contactId, Bytes.random(16), false, Message.KIND_NOTE, seconds.toString(), at, Message.RECEIVED)
    }
}

/** Dispatch once for newly committed data even if sending the acknowledgement fails. */
internal inline fun acknowledgeStored(after: List<() -> Unit>, sendReceipt: () -> Unit) {
    try {
        sendReceipt()
    } finally {
        after.forEach { it() }
    }
}
