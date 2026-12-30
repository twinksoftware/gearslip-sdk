package app.seb3thehacker.gearslip.sdk

import org.json.JSONObject

/** The assistant protocol version this SDK speaks. It is separate from [Screen.PROTOCOL]. */
const val ASSISTANT_PROTOCOL = 1

/** Something the user said that the host had no command for. */
data class AssistantRequest(
    val text: String,
    /** The language of [text] as a BCP 47 tag such as "en-US"; may be empty. */
    val language: String = "",
    /** The id your last answer gave, when this phrase continues that conversation. */
    val conversationId: String? = null,
    /** Whether the host can run an answer made with [AssistantAnswer.run]. */
    val canRunCommands: Boolean = false,
) {
    internal companion object {
        /** Null when there is no phrase to answer. */
        fun parse(json: String?): AssistantRequest? {
            val o = runCatching { JSONObject(json ?: return null) }.getOrNull() ?: return null
            val text = o.optString("text").trim()
            if (text.isEmpty()) return null
            return AssistantRequest(
                text = text,
                language = o.optString("language"),
                conversationId = o.optString("conversationId").ifEmpty { null },
                canRunCommands = o.optBoolean("canRunCommands"),
            )
        }
    }
}

/** What to do about a phrase: speak [say], or run [run]. Make one with [say] or [run]. */
class AssistantAnswer private constructor(
    val say: String?,
    val run: String?,
    val conversationId: String?,
    val expectsReply: Boolean,
) {
    /** The JSON the host reads. */
    internal fun toJson(): String = JSONObject().apply {
        put("protocol", ASSISTANT_PROTOCOL)
        say?.let { put("say", it) }
        run?.let { put("run", it) }
        conversationId?.let { put("conversationId", it) }
        if (expectsReply) put("expectsReply", true)
    }.toString()

    companion object {
        /** Longer answers are cut here, at the end of a word. */
        const val MAX_SAY = 1000
        const val MAX_COMMAND = 200

        /**
         * Words to speak. Set [expectsReply] when they ask a question, and the host listens once
         * more. The reply arrives as a new request with the same [conversationId].
         */
        fun say(text: String, conversationId: String? = null, expectsReply: Boolean = false): AssistantAnswer {
            require(text.isNotBlank()) { "an answer needs words to say" }
            return AssistantAnswer(cut(text.trim()), null, conversationId, expectsReply)
        }

        /**
         * A command for the host, worded as the user would say it: "pause the music". Use it only
         * when [AssistantRequest.canRunCommands] is true. The host may refuse a command; Gearslip
         * never places a call for an assistant.
         */
        fun run(command: String, conversationId: String? = null): AssistantAnswer {
            require(command.isNotBlank()) { "a command can't be blank" }
            require(command.length <= MAX_COMMAND) { "a command has $MAX_COMMAND characters at most" }
            return AssistantAnswer(null, command.trim(), conversationId, expectsReply = false)
        }

        private fun cut(text: String): String {
            if (text.length <= MAX_SAY) return text
            val head = text.take(MAX_SAY)
            // Text without spaces, such as Japanese, has no word end to look for.
            val end = head.indexOfLast { it.isWhitespace() }
            return if (end > MAX_SAY / 2) head.take(end).trimEnd() else head
        }
    }
}
