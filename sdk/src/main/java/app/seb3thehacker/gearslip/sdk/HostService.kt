package app.seb3thehacker.gearslip.sdk

import android.app.Service
import android.content.pm.PackageManager
import android.os.Binder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** What [GearslipAppService] and [GearslipAssistantService] share: the check on who is calling. */
abstract class HostService internal constructor() : Service() {

    /**
     * The hosts allowed to use your service: SHA-256 digests of their signing certificates, as 64
     * lowercase hex characters. Gearslip's own is the default. Add the digest of a Gearslip you
     * signed yourself to test with it; anything else that binds your service is refused.
     */
    open val trustedHosts: Set<String> get() = setOf(GEARSLIP_DIGEST)

    private val checkedUids = ConcurrentHashMap<Int, Boolean>()

    /** Refuses a call from anything not signed with a [trustedHosts] key. Call it on the binder thread. */
    internal fun checkCaller() {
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

    companion object {
        /** The SHA-256 of Gearslip's release signing certificate. */
        const val GEARSLIP_DIGEST = "4cc56ebdd13a54d260eca9b7e2b2ae6b30e2f225bfda8f508f0709edf084948b"

        /** The permission your service must require, so only Gearslip can bind it. */
        const val BIND_PERMISSION = "app.seb3thehacker.gearslip.permission.BIND_APP"
    }
}
