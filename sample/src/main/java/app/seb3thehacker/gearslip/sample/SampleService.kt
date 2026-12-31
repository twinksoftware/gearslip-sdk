package app.seb3thehacker.gearslip.sample

import app.seb3thehacker.gearslip.sdk.CardResult
import app.seb3thehacker.gearslip.sdk.GearslipAppService
import app.seb3thehacker.gearslip.sdk.GearslipCards
import app.seb3thehacker.gearslip.sdk.Glyph
import app.seb3thehacker.gearslip.sdk.MediaCommand
import app.seb3thehacker.gearslip.sdk.Screen
import app.seb3thehacker.gearslip.sdk.gridScreen
import app.seb3thehacker.gearslip.sdk.listScreen
import app.seb3thehacker.gearslip.sdk.messageScreen
import app.seb3thehacker.gearslip.sdk.paneScreen

/**
 * Every part of protocol version 1 in one small app: a list, a grid, a pane, a message, a text
 * field, the car's state, the music controls, and a nav bar card. Each tap changes [page] or [count] and calls
 * [invalidate], and Gearslip asks [onGetScreen] for the new screen.
 */
class SampleService : GearslipAppService() {

    private enum class Page { HOME, COUNTER, NOTE, CAR, MUSIC, PARKED, BYE }

    private var page = Page.HOME
    private var count = 0
    private var note = ""
    private var card: CardResult? = null

    override fun onCarStart() {
        // The driver left last time; start again at the top.
        page = Page.HOME
    }

    override fun onGetScreen(): Screen = when (page) {
        Page.HOME -> listScreen("Gearslip sample") {
            item("counter", "Counter", "A pane with two buttons", Glyph.ADD)
            item("note", "Note", note.ifEmpty { "A text field, for a parked car" }, Glyph.SEARCH, parkedOnly = true)
            item("car", "This car", "What Gearslip knows about it", Glyph.INFO)
            item("music", "Music", "Control whatever is playing", Glyph.PLAY)
            item("card", "Card", cardNote(), Glyph.INFO)
            item("parked", "Parked only", "A screen covered while the car moves", Glyph.PLACE)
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
        Page.PARKED -> listScreen("Parked only", parkedOnly = true) {
            item("quiz", "Who leads Stray Kids?", "Bang Chan")
            action("home", "Done", Glyph.CHECK, primary = true)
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
            "parked" -> page = Page.PARKED
            "bye" -> page = Page.BYE
            "home" -> page = Page.HOME
            "plus" -> count++
            "card" -> toggleCard()
            "refresh" -> Unit
            "previous" -> mediaCommand(MediaCommand.PREVIOUS)
            "toggle" -> mediaCommand(MediaCommand.TOGGLE)
            "next" -> mediaCommand(MediaCommand.NEXT)
            "leave" -> return finish()
        }
        invalidate()
    }

    private fun cardNote() = when (card) {
        CardResult.SHOWN -> "In the nav bar. Tap to remove it"
        CardResult.OFF -> "Turn on cards in Gearslip's Nav bar settings"
        CardResult.UNAVAILABLE -> "This Gearslip doesn't take cards"
        else -> "Put one in the nav bar"
    }

    private fun toggleCard() {
        // The release build first, then a debug build.
        val hosts = listOf(GearslipCards.GEARSLIP_PACKAGE, "${GearslipCards.GEARSLIP_PACKAGE}.dev")
        val shown = card == CardResult.SHOWN
        var result = CardResult.UNAVAILABLE
        for (host in hosts) {
            result = if (shown) {
                GearslipCards.remove(this, "sample", host)
            } else {
                GearslipCards.show(this, "sample", "Stray Kids", "Comeback on Friday", host = host)
            }
            if (result != CardResult.UNAVAILABLE) break
        }
        card = result
    }

    override fun onTextInput(fieldId: String, text: String) {
        if (fieldId == "note") {
            note = text
            invalidate()
        }
    }
}
