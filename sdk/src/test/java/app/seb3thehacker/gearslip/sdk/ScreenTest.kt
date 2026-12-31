package app.seb3thehacker.gearslip.sdk

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class ScreenTest {

    @Test
    fun writesTheDocsExample() {
        val json = JSONObject(
            listScreen("Stations") {
                item("r6", "BBC Radio 6", "Music", Glyph.PLAY)
                item("r4", "BBC Radio 4", "Speech", Glyph.PLAY)
                action("refresh", "Refresh", Glyph.REFRESH, primary = true)
            }.toJson(),
        )
        assertEquals(1, json.getInt("protocol"))
        assertEquals("list", json.getString("type"))
        assertEquals("Stations", json.getString("title"))
        assertEquals("r4", json.getJSONArray("items").getJSONObject(1).getString("id"))
        assertEquals("play", json.getJSONArray("items").getJSONObject(0).getString("icon"))
        assertEquals(true, json.getJSONArray("actions").getJSONObject(0).getBoolean("primary"))
    }

    @Test
    fun writesInputsAndMessages() {
        val list = JSONObject(listScreen("Find") { input("q", "Search", value = "jazz", hint = "Type a name") }.toJson())
        val field = list.getJSONArray("items").getJSONObject(0)
        assertEquals("input", field.getString("type"))
        assertEquals("jazz", field.getString("value"))
        assertEquals("Type a name", field.getString("subtitle"))

        val message = JSONObject(messageScreen("Signed out.") { action("in", "Sign in") }.toJson())
        assertEquals("Signed out.", message.getString("text"))
        assertFalse(message.has("items"))
    }

    @Test
    fun refusesWhatGearslipWouldCut() {
        assertThrows(IllegalArgumentException::class.java) {
            paneScreen("Too many") { (1..5).forEach { item("$it", "Row $it") } }
        }
        assertThrows(IllegalArgumentException::class.java) {
            listScreen("Twice") { item("a", "A"); item("a", "B") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            listScreen("Buttons") { (1..3).forEach { action("$it", "B $it") } }
        }
    }

    @Test
    fun marksWhatIsParkedOnly() {
        val json = JSONObject(
            listScreen("Quiz", parkedOnly = true) {
                item("q", "Question", parkedOnly = true)
                input("a", "Answer", parkedOnly = true)
                item("score", "Score")
                action("next", "Next", parkedOnly = true)
            }.toJson(),
        )
        assertEquals(true, json.getBoolean("parkedOnly"))
        val items = json.getJSONArray("items")
        assertEquals(true, items.getJSONObject(0).getBoolean("parkedOnly"))
        assertEquals(true, items.getJSONObject(1).getBoolean("parkedOnly"))
        assertFalse(items.getJSONObject(2).has("parkedOnly"))
        assertEquals(true, json.getJSONArray("actions").getJSONObject(0).getBoolean("parkedOnly"))
        assertFalse(JSONObject(listScreen("Plain") {}.toJson()).has("parkedOnly"))
    }

    @Test
    fun readsTheCar() {
        val env = CarEnvironment.parse("""{"protocol":1,"darkOutside":true,"moving":false,"frameWidth":800,"frameHeight":480,"densityDpi":160,"batteryPercent":82,"charging":true,"vehicle":"Honda"}""")!!
        assertEquals(800, env.frameWidth)
        assertEquals("Honda", env.vehicle)
        assertEquals(null, NowPlaying.parse("{}"))
        assertEquals("Sleepwalk", NowPlaying.parse("""{"title":"Sleepwalk","artist":"Santo & Johnny","playing":true,"durationMs":142000}""")!!.title)
    }
}
