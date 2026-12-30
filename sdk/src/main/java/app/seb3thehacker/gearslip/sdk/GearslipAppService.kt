package app.seb3thehacker.gearslip.sdk

import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import app.seb3thehacker.gearslip.api.IGearslipApp
import app.seb3thehacker.gearslip.api.IGearslipHost
import app.seb3thehacker.gearslip.api.IScreenCallback

/**
 * The base of a Gearslip app. Extend it, return your screen from [onGetScreen], and declare the
 * service in your manifest as the README shows.
 *
 * Gearslip binds the service when the driver opens your tile and unbinds it when they leave.
 * This class answers the version handshake, and it runs every callback below on the main
 * thread, so you never touch a binder thread yourself.
 */
abstract class GearslipAppService : HostService() {

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var host: IGearslipHost? = null

    /** True between [onCarStart] and [onCarStop]. */
    protected var started = false
        private set

    /** Describe the screen to show now. Called again after each [invalidate]. */
    abstract fun onGetScreen(): Screen

    /** The driver opened your app on the car screen. */
    open fun onCarStart() {}

    /** The driver left your app. Gearslip unbinds right after. */
    open fun onCarStop() {}

    /** The driver tapped the item or action with this id. */
    open fun onAction(id: String) {}

    /** What a text field holds now. It arrives as the driver types, not only at the end. */
    open fun onTextInput(fieldId: String, text: String) {}

    /** Your screen changed. Gearslip asks [onGetScreen] again, once however often you call this. */
    fun invalidate() = host { it.invalidate() }

    /** Opens the car keyboard for [fieldId]. The text arrives at [onTextInput]. */
    fun requestTextInput(fieldId: String, prompt: String, initialText: String = "") =
        host { it.requestTextInput(fieldId, prompt, initialText) }

    /** The car's state now, or null when Gearslip isn't connected. */
    fun environment(): CarEnvironment? = CarEnvironment.parse(hostResult { it.environment })

    /** What the car is playing, or null when nothing is. */
    fun nowPlaying(): NowPlaying? = NowPlaying.parse(hostResult { it.nowPlaying })

    /** Sends a transport command to whichever app is playing. */
    fun mediaCommand(command: MediaCommand) = host { it.mediaCommand(command.wire) }

    /** Leaves your app and goes back to Gearslip's launcher. */
    fun finish() = host { it.finish() }

    final override fun onBind(intent: Intent?): IBinder = binder

    override fun onUnbind(intent: Intent?): Boolean {
        host = null
        if (started) main.post { stop() }
        return false
    }

    private fun stop() {
        if (!started) return
        started = false
        onCarStop()
    }

    private fun host(block: (IGearslipHost) -> Unit) {
        val h = host ?: return
        try {
            block(h)
        } catch (e: RemoteException) {
            Log.w(TAG, "Gearslip went away", e)
        }
    }

    private fun hostResult(block: (IGearslipHost) -> String?): String? {
        val h = host ?: return null
        return try {
            block(h)
        } catch (e: RemoteException) {
            null
        }
    }

    private val binder = object : IGearslipApp.Stub() {
        override fun negotiate(hostVersion: Int): Int {
            checkCaller()
            return minOf(hostVersion, Screen.PROTOCOL).coerceAtLeast(1)
        }

        override fun onCreate(host: IGearslipHost?) {
            checkCaller()
            this@GearslipAppService.host = host
        }

        override fun onStart() {
            checkCaller()
            main.post {
                started = true
                onCarStart()
            }
        }

        override fun onStop() {
            checkCaller()
            main.post { stop() }
        }

        override fun getScreen(callback: IScreenCallback?) {
            checkCaller()
            callback ?: return
            main.post {
                try {
                    val json = try {
                        onGetScreen().toJson()
                    } catch (e: Exception) {
                        Log.e(TAG, "onGetScreen failed", e)
                        callback.onError(e.message ?: e.javaClass.simpleName)
                        return@post
                    }
                    callback.onScreen(json)
                } catch (e: RemoteException) {
                    Log.w(TAG, "Gearslip went away before the screen arrived", e)
                }
            }
        }

        override fun onAction(actionId: String?) {
            checkCaller()
            actionId ?: return
            main.post { this@GearslipAppService.onAction(actionId) }
        }

        override fun onTextInput(fieldId: String?, text: String?) {
            checkCaller()
            fieldId ?: return
            main.post { this@GearslipAppService.onTextInput(fieldId, text.orEmpty()) }
        }
    }

    private companion object {
        const val TAG = "GearslipApp"
    }
}
