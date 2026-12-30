# Gearslip SDK

Write an app for the car screen of [Gearslip](https://github.com/twinksoftware/gearslip). Your
app describes each screen as a list, a grid, a pane, or a message, and Gearslip draws it in the
car's own style. Your app draws nothing, so every screen stays readable at a glance.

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
    implementation("com.github.twinksoftware:gearslip-sdk:1.0.0")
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

## The sample

`sample/` uses every part of version 1. Build it with `./gradlew :sample:assembleDebug`, install
it beside Gearslip, and open Gearslip sample from the car's app grid.

## Works with Gearslip

An app built with this library gets the "Works with Gearslip" mark in Gearslip on its own, with no
manifest flag. To show it off in your README, use the badge from
[Works with Gearslip](https://github.com/twinksoftware/gearslip/blob/main/docs/BUILDING_APPS.md#works-with-gearslip)
in the app guide. Put your package name after `app=` in the badge's link, and on a phone with
Gearslip it opens your app's page.

## License

Apache License 2.0. See [LICENSE](LICENSE). Gearslip itself is licensed under AGPL-3.0, and this
library is separate from it, so an app of any license can use it.
