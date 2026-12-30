package app.seb3thehacker.gearslip.sdk

import android.content.Intent
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import app.seb3thehacker.gearslip.api.IAssistantCallback
import app.seb3thehacker.gearslip.api.IGearslipAssistant

/**
 * The base of an assistant: it answers what the user said when Gearslip has no command for it.
 * Extend it, answer in [onAsk], and declare the service in your manifest as the README shows.
 *
 * You get the text of the phrase, its language and a conversation id. You never get audio.
 */
abstract class GearslipAssistantService : HostService() {

    private val answers = PendingAnswers()

    /**
     * Answer the phrase. This runs on a worker thread, so you can wait for a server here, but
     * Gearslip gives up after 20 seconds. If the user cancels, the thread is interrupted and
     * your answer is dropped.
     *
     * An exception makes Gearslip say that the app didn't answer. To say something more useful,
     * such as "I can't reach your server", catch it and return that.
     *
     * The phrase is private. Don't log it.
     */
    abstract fun onAsk(request: AssistantRequest): AssistantAnswer

    final override fun onBind(intent: Intent?): IBinder = binder

    override fun onUnbind(intent: Intent?): Boolean {
        answers.cancelAll()
        return false
    }

    override fun onDestroy() {
        answers.close()
        super.onDestroy()
    }

    /** The answer as JSON, or null when there is none to give. */
    private fun answer(requestJson: String?): String? {
        val request = AssistantRequest.parse(requestJson) ?: return null
        return try {
            val answer = onAsk(request)
            if (answer.run != null && !request.canRunCommands) {
                Log.w(TAG, "onAsk returned a command, but this host can't run commands")
                null
            } else {
                answer.toJson()
            }
        } catch (_: InterruptedException) {
            null
        } catch (e: Throwable) {
            // The message is left out: it could quote the phrase, as a failed URL does.
            Log.e(TAG, "onAsk failed: ${e.javaClass.name}\n" + e.stackTrace.joinToString("\n") { "    at $it" })
            null
        }
    }

    private val binder = object : IGearslipAssistant.Stub() {
        override fun negotiate(hostVersion: Int): Int {
            checkCaller()
            return minOf(hostVersion, ASSISTANT_PROTOCOL).coerceAtLeast(1)
        }

        override fun ask(requestId: String?, requestJson: String?, callback: IAssistantCallback?) {
            checkCaller()
            if (requestId == null || callback == null) return
            answers.start(requestId, { answer(requestJson) }) { json ->
                try {
                    if (json != null) callback.onAnswer(requestId, json) else callback.onError(requestId)
                } catch (_: RemoteException) {
                    Log.w(TAG, "Gearslip went away before the answer arrived")
                }
            }
        }

        override fun cancel(requestId: String?) {
            checkCaller()
            requestId?.let(answers::cancel)
        }
    }

    private companion object {
        const val TAG = "GearslipAssistant"
    }
}
