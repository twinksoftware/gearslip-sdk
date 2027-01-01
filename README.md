# Gearslip SDK

Write an app for the car screen of [Gearslip](https://github.com/twinksoftware/gearslip). Your
app describes each screen as a list, a grid, a pane, or a message, and Gearslip draws it in the
car's own style. Your app draws nothing, so every screen stays readable at a glance. An app can
also [answer voice commands](#answer-voice-commands)
and [put cards in the nav bar](#put-a-card-in-the-nav-bar), and a map app can
[speak its own directions](#speak-your-own-directions).

The full protocol is in Gearslip's
[BUILDING_APPS.md](https://github.com/twinksoftware/gearslip/blob/main/docs/BUILDING_APPS.md#gearslip-apps).
This library handles the binder side for you.

## Add it

In `settings.gradle.kts`, add JitPack to your repositories:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Then add the library:

```kotlin
dependencies {
    implementation("com.github.twinksoftware:gearslip-sdk:1.3.0")
}
```

## Write a screen

```kotlin
class RadioService : GearslipAppService() {

    override fun onGetScreen() = listScreen("Stations") {
        item("r6", "BBC Radio 6", "Music", Glyph.PLAY)
        item("r4", "BBC Radio 4", "Speech", Glyph.PLAY)
        action("refresh", "Refresh", Glyph.REFRESH, primary = true)
    }

    override fun onAction(id: String) {
        // Play the station, then ask Gearslip to draw the screen again.
        invalidate()
    }
}
```

Declare the service in your manifest:

```xml
<service
    android:name=".RadioService"
    android:exported="true"
    android:permission="app.seb3thehacker.gearslip.permission.BIND_APP">
    <intent-filter>
        <action android:name="app.seb3thehacker.gearslip.APP" />
    </intent-filter>
    <meta-data
        android:name="app.seb3thehacker.gearslip.version"
        android:value="1" />
</service>
```

The permission keeps every other app on the phone out: only apps signed with Gearslip's key hold
it, and Gearslip skips a service that doesn't require it. The base service also checks that the
caller is signed with Gearslip's certificate. To test with a Gearslip you signed yourself, add
your key's SHA-256 digest:

```kotlin
override val trustedHosts = setOf(GEARSLIP_DIGEST, "your 64-character digest")
```

Gearslip shows your app in its launcher under your app's name and icon. It binds the service
when the driver opens your tile and unbinds it when they leave.

## While the car moves

From the release after 0.6.1, Gearslip covers your app while the car moves unless you declare it
made for driving. Add this line inside your `<service>`, but only if a driver can use your app at a
glance:

```xml
<meta-data
    android:name="distractionOptimized"
    android:value="true" />
```

Games and video apps stay covered whatever they declare. Set `android:appCategory` to `game` or
`video` on your `<application>` if yours is one.

If only part of your app needs a parked car, declare the app made for driving and mark that part:

```kotlin
listScreen("Quiz") {
    item("score", "Score", "12 points")
    item("play", "Next question", parkedOnly = true)
}
```

`parkedOnly` works on an item, a text field, a button, or a whole screen. The limits and the rules
for apps are in
[the app guide](https://github.com/twinksoftware/gearslip/blob/main/docs/BUILDING_APPS.md#driving-rules).

## What you get

| Call | What it does |
| --- | --- |
| `onGetScreen()` | Returns the screen to show now. |
| `onAction(id)` | The driver tapped an item or a button. |
| `onTextInput(fieldId, text)` | What a text field holds, sent as the driver types. |
| `onCarStart()`, `onCarStop()` | The driver opened or left your app. |
| `invalidate()` | Your screen changed. Gearslip asks for it again. |
| `requestTextInput(fieldId, prompt)` | Opens the car keyboard. |
| `environment()` | Screen size, dark outside, moving, battery, and the car's name. |
| `nowPlaying()`, `mediaCommand(...)` | Reads and controls whatever the car is playing. |
| `finish()` | Goes back to Gearslip's launcher. |

Every callback runs on the main thread. The builders refuse a screen Gearslip would cut: more
than 12 items, more than 4 in a pane, more than 2 buttons, or a repeated id.

## Answer voice commands

Your app can also be an assistant. When the driver says something Gearslip has no command for,
Gearslip sends the text to the one assistant the driver picked and speaks the answer. An app can
have a screen, an assistant, or both. Gearslip doesn't have assistant support in a release yet.

```kotlin
class MyAssistant : GearslipAssistantService() {

    override fun onAsk(request: AssistantRequest): AssistantAnswer = try {
        AssistantAnswer.say(myServer.answer(request.text, request.language))
    } catch (e: IOException) {
        AssistantAnswer.say("I can't reach your server.")
    }
}
```

Declare it like a screen service, with the `ASSISTANT` action:

```xml
<service
    android:name=".MyAssistant"
    android:exported="true"
    android:permission="app.seb3thehacker.gearslip.permission.BIND_APP">
    <intent-filter>
        <action android:name="app.seb3thehacker.gearslip.ASSISTANT" />
    </intent-filter>
    <meta-data
        android:name="app.seb3thehacker.gearslip.version"
        android:value="1" />
</service>
```

The version here is the assistant protocol's, which counts separately from the screen protocol's.

`onAsk` runs on a worker thread, so it can wait for a server. The request holds four things:

| Field | What it holds |
| --- | --- |
| `text` | What the driver said. You never get audio, location, contacts, or car data. |
| `language` | The language of the text, such as `en-US`. |
| `conversationId` | The id from your last answer, when the driver is replying to it. |
| `canRunCommands` | Whether you may answer with a command. |

Return one of two answers:

- `AssistantAnswer.say("The garage is open.")` speaks the words. To ask a question back, pass
  `expectsReply = true` and a `conversationId`, and Gearslip listens once more.
- `AssistantAnswer.run("next song")` runs a Gearslip command, worded as the driver would say it.
  Gearslip never places a call for an assistant.

Keep answers short, because the driver hears every word. The library cuts them at 1,000
characters. Gearslip waits 20 seconds, then tells the driver your app didn't answer; it says the
same when `onAsk` throws. The driver's words are private, so don't log them.

## Put a card in the nav bar

A card is a title, a line of text, and a picture or GIF, shown beside the next turn and the music.
Your app can send one without a screen or a service. Gearslip doesn't have cards in a release yet.

![A mockup of the car screen with two cards in the nav bar](docs/cards.png)

![Mockups of a card with a title and text, with a picture or GIF, and with a picture alone](docs/card-shapes.png)

```kotlin
val result = GearslipCards.show(context, "laundry", "Laundry", "Done in 5 minutes", seconds = 600)
GearslipCards.remove(context, "laundry")
```

The car asks the driver to allow your app when it sends its first card. Until the driver does,
`show` returns `CardResult.OFF`. The fields, limits and pictures are in
[the app guide](https://github.com/twinksoftware/gearslip/blob/main/docs/BUILDING_APPS.md#cards).

## Speak your own directions

A map app built with the Car App Library can play its own spoken directions on the car's
directions channel. Without this, Gearslip reads the turns aloud in its own voice. Gearslip doesn't
have the service for this yet, so binding fails for now; play your prompts on the phone when it does.

Bind the service in the package your `CarContext` names:

```kotlin
val host = carContext.hostInfo?.packageName ?: return
val intent = Intent("app.seb3thehacker.gearslip.action.MAP_VOICE").setPackage(host)
carContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
```

In `onServiceConnected`, call `IMapVoice.Stub.asInterface(service)`. The interface has six calls:

| Call | What it does |
| --- | --- |
| `version()` | Returns the version Gearslip speaks, which is 2. |
| `claim()` | Returns the sample rate and channel count to send, or an empty array when the car can't take your voice. |
| `speak(pcm)` | Plays one prompt from the read end of a pipe. Returns false when Gearslip refuses it. |
| `destination(place)` | Tells Gearslip where the route ends, as latitude and longitude, or that it is over with an empty array. Call it only when `version()` returns 2 or more. |
| `route(points)` | Gives Gearslip the whole route to draw, as latitude, longitude, latitude, longitude, and so on, or an empty array when it is over. Call it in place of `destination()`, when a route starts and after each reroute. Keep it to 4,000 points. Needs version 2 too. |
| `traffic(stretches)` | Gives Gearslip the slow parts of that route, as start, end, level, start, end, level, and so on. Start and end are fractions of the route's length, from 0 to 1, and level is 1 (moderate), 2 (heavy), or 3 (severe). Call it after `route()`, which clears it, and whenever the traffic changes. Needs version 2 too. |

Call `claim()` before each prompt. Then create a pipe, pass its read end to `speak()`, write the
prompt to the other end as 16-bit little-endian PCM, and close it when the prompt ends. Write about
100 ms ahead of play. A newer prompt replaces one still playing. When `claim()` returns an empty
array or `speak()` returns false, play the prompt on the phone.

Gearslip answers only the map app it is showing in the car.

## The sample

`sample/` uses every part of version 1 and sends a card. Build it with `./gradlew :sample:assembleDebug`, install
it beside Gearslip, and open Gearslip sample from the car's app grid.

It also holds Echo assistant, which repeats what you say. These phrases test the rest:

| Say | What it does |
| --- | --- |
| "Answer late" | Answers after 25 seconds, which is too late. |
| "Throw an error" | Throws an exception in `onAsk`. |
| "Crash" | Kills its own process. |
| "Run a command" | Asks Gearslip to show your apps. |
| "Try a call" | Asks Gearslip to call Felix, which Gearslip refuses. |
| "Ask me a question" | Asks a question and waits for your reply. |

## Works with Gearslip

An app built with this library gets the "Works with Gearslip" mark in Gearslip on its own, with no
manifest flag. To show it off in your README, use the badge from
[Works with Gearslip](https://github.com/twinksoftware/gearslip/blob/main/docs/BUILDING_APPS.md#works-with-gearslip)
in the app guide. Put your package name after `app=` in the badge's link, and on a phone with
Gearslip it opens your app's page.

## License

Apache License 2.0. See [LICENSE](LICENSE). Gearslip itself is licensed under AGPL-3.0, and this
library is separate from it, so an app of any license can use it.
