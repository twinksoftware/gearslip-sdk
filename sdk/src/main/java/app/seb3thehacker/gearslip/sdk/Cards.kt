package app.seb3thehacker.gearslip.sdk

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log

/** What Gearslip did with a card. */
enum class CardResult(internal val wire: String) {
    SHOWN("shown"),

    /** The text shows, but Gearslip couldn't read the picture. */
    SHOWN_WITHOUT_PICTURE("shown_without_picture"),
    REMOVED("removed"),

    /** The driver has cards, or your app's cards, turned off. */
    OFF("off"),

    /** There was no title, text or readable picture to show. */
    EMPTY("empty"),

    /** Gearslip isn't installed, or is too old to take cards. */
    UNAVAILABLE("");

    internal companion object {
        fun of(wire: String?): CardResult = entries.firstOrNull { it.wire == wire } ?: UNAVAILABLE
    }
}

/**
 * Small cards in Gearslip's nav bar, beside the next turn and the music. Your app needs no screen
 * and no service to send one.
 *
 * The calls block until Gearslip answers, which takes longer with a picture, so keep those off the
 * main thread.
 */
object GearslipCards {
    const val GEARSLIP_PACKAGE = "app.seb3thehacker.gearslip"

    /** Gearslip broadcasts this to your app when a car connects. Answer it with a fresh card. */
    const val ACTION_WANTED = "app.seb3thehacker.gearslip.action.CARDS_WANTED"

    /**
     * Shows a card, or replaces your card with the same [id].
     *
     * @param title up to 40 characters.
     * @param text up to 80 characters.
     * @param picture a `content://` address from your own app's provider, such as a FileProvider.
     * @param seconds how long the card stays. Null means a day, which is also the most.
     * @param host change this only to test with a Gearslip you built yourself.
     */
    fun show(
        context: Context,
        id: String,
        title: String = "",
        text: String = "",
        picture: Uri? = null,
        seconds: Long? = null,
        host: String = GEARSLIP_PACKAGE,
    ): CardResult {
        if (picture != null) {
            // Gearslip reads the picture itself, so it needs your leave.
            runCatching { context.grantUriPermission(host, picture, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                .onFailure { Log.w(TAG, "Couldn't let Gearslip read the picture", it) }
        }
        val extras = Bundle().apply {
            putString("id", id)
            putString("title", title)
            putString("text", text)
            picture?.let { putString("picture", it.toString()) }
            seconds?.let { putLong("seconds", it) }
        }
        return call(context, host, "show", extras)
    }

    /** Takes your card with this [id] out of the bar. */
    fun remove(context: Context, id: String, host: String = GEARSLIP_PACKAGE): CardResult =
        call(context, host, "remove", Bundle().apply { putString("id", id) })

    private fun call(context: Context, host: String, method: String, extras: Bundle): CardResult = try {
        CardResult.of(context.contentResolver.call(Uri.parse("content://$host.cards"), method, null, extras)?.getString("result"))
    } catch (e: Exception) {
        // No such provider, or Gearslip died while answering.
        Log.w(TAG, "Couldn't reach Gearslip", e)
        CardResult.UNAVAILABLE
    }

    private const val TAG = "GearslipCards"
}
