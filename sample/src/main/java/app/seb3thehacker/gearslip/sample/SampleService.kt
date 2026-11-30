package app.seb3thehacker.gearslip.sample

import app.seb3thehacker.gearslip.sdk.GearslipAppService
import app.seb3thehacker.gearslip.sdk.Glyph
import app.seb3thehacker.gearslip.sdk.MediaCommand
import app.seb3thehacker.gearslip.sdk.Screen
import app.seb3thehacker.gearslip.sdk.gridScreen
import app.seb3thehacker.gearslip.sdk.listScreen
import app.seb3thehacker.gearslip.sdk.messageScreen
import app.seb3thehacker.gearslip.sdk.paneScreen

/**
 * Every part of protocol version 1 in one small app: a list, a grid, a pane, a message, a text
 * field, the car's state, and the music controls. Each tap changes [page] or [count] and calls
 * [invalidate], and Gearslip asks [onGetScreen] for the new screen.
 */
class SampleService : GearslipAppService() {

    private enum class Page { HOME, COUNTER, NOTE, CAR, MUSIC, BYE }

    private var page = Page.HOME
    private var count = 0
    private var note = ""

    override fun onCarStart() {
        // The driver left last time; start again at the top.
        page = Page.HOME
    }

    override fun onGetScreen(): Screen = when (page) {
        Page.HOME -> listScreen("Gearslip sample") {
            item("counter", "Counter", "A pane with two buttons", Glyph.ADD)
            item("note", "Note", note.ifEmpty { "A text field" }, Glyph.SEARCH)
            item("car", "This car", "What Gearslip knows about it", Glyph.INFO)
            item("music", "Music", "Control whatever is playing", Glyph.PLAY)
            item("bye", "Leave", "A message, then back to the launcher", Glyph.HOME)
        }
        Page.COUNTER -> paneScreen("Counter") {
            item("value", "$count", if (count == 1) "tap" else "taps")
            action("plus", "Add one", Glyph.ADD, primary = true)
            action("home", "Done", Glyph.CHECK)
        }
        Page.NOTE -> listScreen("Note") {
            input("note", "Your note", value = note, hint = "Tap to type")
            action("home", "Done", Glyph.CHECK, primary = true)
        }
        Page.CAR -> {
            val car = environment()
            paneScreen("This car") {
                if (car == null) {
                    item("none", "Gearslip didn't answer")
                } else {
                    item("screen", "${car.frameWidth} × ${car.frameHeight}", "${car.densityDpi} dpi")
                    item("light", if (car.darkOutside) "Dark outside" else "Light outside", if (car.moving) "Moving" else "Parked")
                    item("battery", if (car.batteryPercent >= 0) "${car.batteryPercent}% battery" else "Battery unknown", if (car.charging) "Charging" else "Not charging")
                    if (car.vehicle.isNotEmpty()) item("vehicle", car.vehicle)
                }
                action("refresh", "Refresh", Glyph.REFRESH, primary = true)
                action("home", "Done", Glyph.CHECK)
            }
        }
        Page.MUSIC -> {
            val now = nowPlaying()
            gridScreen(now?.let { "${it.title} · ${it.artist}" } ?: "Nothing playing") {
                item("previous", "Previous", icon = Glyph.PREVIOUS)
                item("toggle", if (now?.playing == true) "Pause" else "Play", icon = if (now?.playing == true) Glyph.PAUSE else Glyph.PLAY)
                item("next", "Next", icon = Glyph.NEXT)
                action("home", "Done", Glyph.CHECK)
            }
        }
        Page.BYE -> messageScreen("Thanks for trying the sample.") {
            action("leave", "Leave", Glyph.HOME, primary = true)
            action("home", "Stay")
        }
    }

    override fun onAction(id: String) {
        when (id) {
            "counter" -> page = Page.COUNTER
            "note" -> page = Page.NOTE
            "car" -> page = Page.CAR
            "music" -> page = Page.MUSIC
            "bye" -> page = Page.BYE
            "home" -> page = Page.HOME
            "plus" -> count++
            "refresh" -> Unit
            "previous" -> mediaCommand(MediaCommand.PREVIOUS)
            "toggle" -> mediaCommand(MediaCommand.TOGGLE)
            "next" -> mediaCommand(MediaCommand.NEXT)
            "leave" -> return finish()
        }
        invalidate()
    }

    override fun onTextInput(fieldId: String, text: String) {
        if (fieldId == "note") {
            note = text
            invalidate()
        }
    }
}
