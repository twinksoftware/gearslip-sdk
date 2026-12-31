package app.seb3thehacker.gearslip.sdk

import org.json.JSONArray
import org.json.JSONObject

/** The glyphs Gearslip draws. Version 1 carries no images. */
enum class Glyph(val wire: String) {
    PLAY("play"), PAUSE("pause"), NEXT("next"), PREVIOUS("previous"), SEARCH("search"),
    SETTINGS("settings"), HOME("home"), APPS("apps"), NOTIFICATIONS("notifications"),
    INFO("info"), SHARE("share"), PLACE("place"), FAVORITE("favorite"), ADD("add"),
    REMOVE("remove"), REFRESH("refresh"), CHECK("check"), ERROR("error"),
}

/**
 * One screen, as Gearslip draws it. Build one with [listScreen], [gridScreen], [paneScreen] or
 * [messageScreen] and return it from [GearslipAppService.onGetScreen].
 */
class Screen internal constructor(
    val type: String,
    val title: String,
    val text: String,
    val items: List<Item>,
    val actions: List<Action>,
    val parkedOnly: Boolean,
) {
    class Item internal constructor(
        val id: String,
        val title: String,
        val subtitle: String?,
        val icon: Glyph?,
        val enabled: Boolean,
        val input: Boolean,
        val value: String?,
        val parkedOnly: Boolean,
    )

    class Action internal constructor(
        val id: String,
        val title: String,
        val icon: Glyph?,
        val primary: Boolean,
        val parkedOnly: Boolean,
    )

    /** The JSON Gearslip reads, as docs/BUILDING_APPS.md specifies. */
    fun toJson(): String {
        val root = JSONObject().put("protocol", PROTOCOL).put("type", type)
        if (title.isNotEmpty()) root.put("title", title)
        if (type == "message") root.put("text", text)
        if (parkedOnly) root.put("parkedOnly", true)
        if (items.isNotEmpty()) {
            root.put("items", JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        item.subtitle?.let { put("subtitle", it) }
                        item.icon?.let { put("icon", it.wire) }
                        if (!item.enabled) put("enabled", false)
                        if (item.input) {
                            put("type", "input")
                            put("value", item.value.orEmpty())
                        }
                        if (item.parkedOnly) put("parkedOnly", true)
                    })
                }
            })
        }
        if (actions.isNotEmpty()) {
            root.put("actions", JSONArray().apply {
                actions.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        a.icon?.let { put("icon", it.wire) }
                        if (a.primary) put("primary", true)
                        if (a.parkedOnly) put("parkedOnly", true)
                    })
                }
            })
        }
        return root.toString()
    }

    companion object {
        /** The protocol version this SDK speaks. */
        const val PROTOCOL = 1

        /** Gearslip shows no more than these and cuts the rest. */
        const val MAX_ITEMS = 12
        const val MAX_PANE_ITEMS = 4
        const val MAX_ACTIONS = 2
    }
}

/**
 * Collects a screen's rows and actions. While the car moves, Gearslip holds back a tap on anything
 * marked `parkedOnly` and tells the driver why.
 */
class ScreenBuilder internal constructor(private val type: String) {
    private val items = mutableListOf<Screen.Item>()
    private val actions = mutableListOf<Screen.Action>()

    /** A row or a tile. Gearslip calls [GearslipAppService.onAction] with [id] when it's tapped. */
    fun item(
        id: String,
        title: String,
        subtitle: String? = null,
        icon: Glyph? = null,
        enabled: Boolean = true,
        parkedOnly: Boolean = false,
    ) {
        require(type != "message") { "a message screen has no items" }
        items += Screen.Item(id, title, subtitle, icon, enabled, input = false, value = null, parkedOnly = parkedOnly)
    }

    /**
     * A text field. Tapping it opens the car keyboard, and what the driver types arrives at
     * [GearslipAppService.onTextInput] under [id]. [hint] shows while [value] is empty.
     */
    fun input(
        id: String,
        title: String,
        value: String = "",
        hint: String? = null,
        icon: Glyph? = null,
        parkedOnly: Boolean = false,
    ) {
        require(type != "message") { "a message screen has no items" }
        items += Screen.Item(id, title, hint, icon, enabled = true, input = true, value = value, parkedOnly = parkedOnly)
    }

    /** A button. Gearslip draws [Screen.MAX_ACTIONS] at most and fills the primary one. */
    fun action(id: String, title: String, icon: Glyph? = null, primary: Boolean = false, parkedOnly: Boolean = false) {
        actions += Screen.Action(id, title, icon, primary, parkedOnly)
    }

    internal fun build(title: String, text: String, parkedOnly: Boolean): Screen {
        val limit = if (type == "pane") Screen.MAX_PANE_ITEMS else Screen.MAX_ITEMS
        require(items.size <= limit) { "a $type screen shows $limit items at most, not ${items.size}" }
        require(actions.size <= Screen.MAX_ACTIONS) { "a screen shows ${Screen.MAX_ACTIONS} actions at most" }
        require(items.map { it.id }.toSet().size == items.size) { "item ids must be unique" }
        return Screen(type, title, text, items.toList(), actions.toList(), parkedOnly)
    }
}

/** A vertical list of rows. Gearslip covers a [parkedOnly] screen while the car moves. */
fun listScreen(title: String, parkedOnly: Boolean = false, block: ScreenBuilder.() -> Unit): Screen =
    ScreenBuilder("list").apply(block).build(title, "", parkedOnly)

/** A grid of tiles. Gearslip covers a [parkedOnly] screen while the car moves. */
fun gridScreen(title: String, parkedOnly: Boolean = false, block: ScreenBuilder.() -> Unit): Screen =
    ScreenBuilder("grid").apply(block).build(title, "", parkedOnly)

/** A few rows beside up to two big buttons. Gearslip covers a [parkedOnly] screen while the car moves. */
fun paneScreen(title: String, parkedOnly: Boolean = false, block: ScreenBuilder.() -> Unit): Screen =
    ScreenBuilder("pane").apply(block).build(title, "", parkedOnly)

/**
 * One message and its buttons. Gearslip shows 120 characters of [text] while the car moves, and
 * covers a [parkedOnly] screen.
 */
fun messageScreen(
    text: String,
    title: String = "",
    parkedOnly: Boolean = false,
    block: ScreenBuilder.() -> Unit = {},
): Screen =
    ScreenBuilder("message").apply(block).build(title, text, parkedOnly)
