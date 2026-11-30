package app.seb3thehacker.gearslip.sdk

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import app.seb3thehacker.gearslip.api.IGearslipApp
import app.seb3thehacker.gearslip.api.IGearslipHost
import app.seb3thehacker.gearslip.api.IScreenCallback
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * The base of a Gearslip app. Extend it, return your screen from [onGetScreen], and declare the
 * service in your manifest as the README shows.
 *
 * Gearslip binds the service when the driver opens your tile and unbinds it when they leave.
 * This class answers the version handshake, and it runs every callback below on the main
 * thread, so you never touch a binder thread yourself.
 */
abstract class GearslipAppService : Service() {

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var host: IGearslipHost? = null

    /** True between [onCarStart] and [onCarStop]. */
    protected var started = false
        private set

    /**
     * The hosts allowed to show your app: SHA-256 digests of their signing certificates, as 64
     * lowercase hex characters. Gearslip's own is the default. Add the digest of a Gearslip you
     * signed yourself to test with it; anything else that binds your service is refused.
     */
    open val trustedHosts: Set<String> get() = setOf(GEARSLIP_DIGEST)

    private val checkedUids = ConcurrentHashMap<Int, Boolean>()

    /** Refuses a call from anything not signed with a [trustedHosts] key. */
    private fun checkCaller() {
        val uid = Binder.getCallingUid()
        val trusted = checkedUids.getOrPut(uid) {
            packageManager.getPackagesForUid(uid).orEmpty().any { signedByTrustedHost(it) }
        }
        if (!trusted) throw SecurityException("uid $uid isn't a trusted Gearslip host")
    }

    private fun signedByTrustedHost(pkg: String): Boolean {
        val info = runCatching { packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES) }.getOrNull()
        val signing = info?.signingInfo ?: return false
        // A key rotation lists the old keys in the history; only the current signers count.
        val certs = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory.takeLast(1).toTypedArray()
        val wanted = trustedHosts.map { it.lowercase() }.toSet()
        return certs.isNotEmpty() && certs.all { cert ->
            MessageDigest.getInstance("SHA-256").digest(cert.toByteArray()).joinToString("") { "%02x".format(it) } in wanted
        }
    }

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

    companion object {
        private const val TAG = "GearslipApp"

        /** The SHA-256 of Gearslip's release signing certificate. */
        const val GEARSLIP_DIGEST = "4cc56ebdd13a54d260eca9b7e2b2ae6b30e2f225bfda8f508f0709edf084948b"

        /** The permission your service must require, so only Gearslip can bind it. */
        const val BIND_PERMISSION = "app.seb3thehacker.gearslip.permission.BIND_APP"
    }
}
