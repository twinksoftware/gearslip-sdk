package app.seb3thehacker.gearslip.sdk

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.SECONDS

class AssistantTest {

    private val answers = PendingAnswers()
    private val delivered = LinkedBlockingQueue<String>()

    @After
    fun close() = answers.close()

    @Test
    fun readsARequest() {
        val full = AssistantRequest.parse("""{"protocol":1,"text":" when is the show ","language":"en-US","conversationId":"c1","canRunCommands":true}""")
        assertEquals(AssistantRequest("when is the show", "en-US", "c1", true), full)
        assertEquals(AssistantRequest("hello"), AssistantRequest.parse("""{"text":"hello"}"""))
    }

    @Test
    fun refusesARequestWithoutAPhrase() {
        listOf(null, "", "not json", "{}", """{"text":"  "}""").forEach { assertNull(AssistantRequest.parse(it)) }
    }

    @Test
    fun writesWordsToSay() {
        val json = JSONObject(AssistantAnswer.say("Which one?", conversationId = "c1", expectsReply = true).toJson())
        assertEquals(1, json.getInt("protocol"))
        assertEquals("Which one?", json.getString("say"))
        assertEquals("c1", json.getString("conversationId"))
        assertTrue(json.getBoolean("expectsReply"))
        assertFalse(json.has("run"))
    }

    @Test
    fun writesACommand() {
        val json = JSONObject(AssistantAnswer.run("next song").toJson())
        assertEquals("next song", json.getString("run"))
        listOf("say", "conversationId", "expectsReply").forEach { assertFalse(json.has(it)) }
    }

    @Test
    fun limitsAnswers() {
        assertEquals("word ".repeat(200).trim(), AssistantAnswer.say("word ".repeat(400)).say)
        assertEquals(AssistantAnswer.MAX_SAY, AssistantAnswer.say("あ".repeat(3000)).say!!.length)
        assertThrows(IllegalArgumentException::class.java) { AssistantAnswer.say(" ") }
        assertThrows(IllegalArgumentException::class.java) { AssistantAnswer.run("") }
        assertThrows(IllegalArgumentException::class.java) { AssistantAnswer.run("a".repeat(201)) }
    }

    @Test
    fun deliversAnAnswerOnce() {
        answers.start("1", { "one" }, delivered::add)
        assertEquals("one", delivered.poll(5, SECONDS))
        answers.cancel("1")
        assertNull(delivered.poll(50, MILLISECONDS))
    }

    @Test
    fun dropsACancelledAnswerAndKeepsTheOthers() {
        val running = CountDownLatch(1)
        val finished = CountDownLatch(1)
        // Ignores the interrupt, as a blocking socket does, and still finishes with an answer.
        answers.start("slow", {
            running.countDown()
            try { Thread.sleep(10_000) } catch (_: InterruptedException) {}
            finished.countDown()
            "late"
        }, delivered::add)
        assertTrue(running.await(5, SECONDS))
        answers.cancel("slow")
        assertTrue("cancel interrupts the work", finished.await(5, SECONDS))

        answers.start("next", { "on time" }, delivered::add)
        assertEquals("on time", delivered.poll(5, SECONDS))
        assertNull(delivered.poll(50, MILLISECONDS))
    }
}
