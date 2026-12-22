package uk.jj.backchannel

import org.junit.Test
import uk.jj.backchannel.core.*
import java.io.IOException

class ConversationRegressionTest {
    private fun database() = MemStorage().apply {
        contactInsert("example", "Example", false, Contact.ACTIVE, null, null, 1)
    }

    @Test fun queuedTextCannotUndoANewerTimerInEitherOrder() {
        repeat(2) { order ->
            val a = database()
            val b = database()
            b.contactSetTimer(1, 300, 1)
            val old = Content.decode(Content.encode(Content.Text(ByteArray(16), 1, "early"))) as Content.Text
            val fresh = Content.decode(Content.encode(Content.Timer(300, 1))) as Content.Timer
            val deliverOld = { b.applyTimer(1, old.expireS, old.timerRevision, false, 3) }
            val deliverNew = { a.applyTimer(1, fresh.seconds, fresh.revision, true, 3) }
            if (order == 0) { deliverOld(); deliverNew() } else { deliverNew(); deliverOld() }
            check(a.contactById(1)!!.timerS == 300 && b.contactById(1)!!.timerS == 300)
            check(old.expireS == 0)
            a.applyTimer(1, 0, 2, true, 4)
            a.applyTimer(1, 300, 1, false, 5)
            check(a.contactById(1)!!.timerS == 0)
        }
    }

    @Test fun conflictingTimersConvergeAndLegacyChangesStillApply() {
        val a = database()
        val b = database()
        a.contactSetTimer(1, 300, 2)
        b.contactSetTimer(1, 3600, 2)
        a.applyTimer(1, 3600, 2, true, 4)
        b.applyTimer(1, 300, 2, true, 4)
        check(a.contactById(1)!!.timerS == 300 && b.contactById(1)!!.timerS == 300)
        a.applyTimer(1, 0, 0, true, 5)
        check(a.contactById(1)!!.timerS == 0)
        a.applyTimer(1, 300, 0, false, 6)
        check(a.contactById(1)!!.timerS == 0)
        check(a.snapshot().contactById(1)!!.timerRevision == 3L)
        val media = Content.Media(ByteArray(16), 3, Content.MEDIA_PHOTO, 20, 30, 0, "note", byteArrayOf(1), 600, 9)
        val back = Content.decode(Content.encode(media)) as Content.Media
        check(back.timerRevision == 9L && back.expireS == 600 && back.data.contentEquals(media.data))
    }

    @Test fun textCrossingEveryChunkBoundaryRoundTrips() {
        for (n in listOf(7998, 7999, 8000, 15999, 23999, 31999)) {
            val original = "x".repeat(n) + "😀Z"
            val result = original.messageParts().map {
                check(it.length <= Content.MAX_TEXT)
                val text = Content.Text(ByteArray(16), 1, it, 300, 7)
                val decoded = Content.decode(Content.encode(text)) as Content.Text
                check(decoded.timerRevision == 7L)
                decoded.text
            }.joinToString("")
            check(result == original)
        }
        check("x😀".completePrefix(2) == "x")
    }

    @Test fun eventsSurviveFailedReceipt() {
        var events = 0
        val callbacks = listOf<() -> Unit>({ events++ })
        try {
            acknowledgeStored(callbacks) { throw IOException("synthetic receipt failure") }
        } catch (_: IOException) {}
        check(events == 1)
        acknowledgeStored(emptyList()) {}
        check(events == 1)
    }

    @Test fun checksAreDueOnAContinuousConnectionAndRetriesAreBounded() {
        check(!Maintenance.due(Maintenance.DAY, 1, true, true))
        check(Maintenance.due(Maintenance.DAY + 1, 1, true, true))
        check(!Maintenance.due(Maintenance.DAY + 1, 1, false, true))
        check(!Maintenance.due(Maintenance.DAY + 1, 1, true, false))
        check((0..6).map { Maintenance.nextRetryMs(it) } ==
            listOf(10000L, 20000L, 40000L, 80000L, 160000L, 300000L, 300000L))
    }
}
