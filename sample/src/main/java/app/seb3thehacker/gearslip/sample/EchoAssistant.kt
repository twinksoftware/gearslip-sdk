package app.seb3thehacker.gearslip.sample

import android.os.Process
import app.seb3thehacker.gearslip.sdk.AssistantAnswer
import app.seb3thehacker.gearslip.sdk.AssistantRequest
import app.seb3thehacker.gearslip.sdk.GearslipAssistantService

/**
 * Repeats what you said. A few phrases do something else, so you can see how Gearslip handles
 * an assistant that is slow, broken or asks a question back. The README lists them.
 */
class EchoAssistant : GearslipAssistantService() {

    override fun onAsk(request: AssistantRequest): AssistantAnswer {
        if (request.conversationId == FAVORITE) {
            return AssistantAnswer.say("${request.text} is a good choice.")
        }
        return when (request.text.lowercase().trim(' ', '.', '!', '?')) {
            "answer late" -> {
                // Gearslip stops waiting after 20 seconds.
                Thread.sleep(25_000)
                AssistantAnswer.say("This answer came too late.")
            }
            "throw an error" -> error("The echo assistant was asked to fail")
            "crash" -> {
                Process.killProcess(Process.myPid())
                error("unreachable")
            }
            "run a command" -> command(request, "show my apps")
            // Gearslip must refuse this one.
            "try a call" -> command(request, "call Felix")
            "ask me a question" ->
                AssistantAnswer.say("What is your favorite Stray Kids song?", conversationId = FAVORITE, expectsReply = true)
            else -> AssistantAnswer.say("You said: ${request.text}")
        }
    }

    private fun command(request: AssistantRequest, command: String) =
        if (request.canRunCommands) AssistantAnswer.run(command) else AssistantAnswer.say("I can't run commands here.")

    private companion object {
        const val FAVORITE = "favorite-song"
    }
}
