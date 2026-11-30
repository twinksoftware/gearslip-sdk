package app.seb3thehacker.gearslip.sdk

import org.json.JSONObject

/**
 * The car's state when you asked. [darkOutside] and [moving] change during a drive, so read them
 * again each time you build a screen. Treat [moving] as a comfort signal, not a safety guarantee:
 * it reads false whenever the phone has no recent GPS fix.
 */
data class CarEnvironment(
    val darkOutside: Boolean,
    val moving: Boolean,
    val frameWidth: Int,
    val frameHeight: Int,
    val densityDpi: Int,
    /** -1 when unknown. */
    val batteryPercent: Int,
    val charging: Boolean,
    /** The car's name as Gearslip knows it; may be empty. */
    val vehicle: String,
) {
    companion object {
        fun parse(json: String?): CarEnvironment? {
            val o = runCatching { JSONObject(json ?: return null) }.getOrNull() ?: return null
            return CarEnvironment(
                darkOutside = o.optBoolean("darkOutside"),
                moving = o.optBoolean("moving"),
                frameWidth = o.optInt("frameWidth"),
                frameHeight = o.optInt("frameHeight"),
                densityDpi = o.optInt("densityDpi"),
                batteryPercent = o.optInt("batteryPercent", -1),
                charging = o.optBoolean("charging"),
                vehicle = o.optString("vehicle"),
            )
        }
    }
}

/** What the car is playing, whichever app owns it. */
data class NowPlaying(val title: String, val artist: String, val playing: Boolean, val durationMs: Long) {
    companion object {
        /** Null when nothing is playing or Gearslip didn't answer. */
        fun parse(json: String?): NowPlaying? {
            val o = runCatching { JSONObject(json ?: return null) }.getOrNull() ?: return null
            if (!o.has("title")) return null
            return NowPlaying(o.optString("title"), o.optString("artist"), o.optBoolean("playing"), o.optLong("durationMs"))
        }
    }
}

/** What [GearslipAppService.mediaCommand] can ask the playing app to do. */
enum class MediaCommand(val wire: String) { PLAY("play"), PAUSE("pause"), TOGGLE("toggle"), NEXT("next"), PREVIOUS("previous") }
