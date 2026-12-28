# AnimatedEditText for Android

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/animated-edit-text?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/animated-edit-text)

Text fields that animate the text as you type, paste and clear, for Jetpack Compose and for XML
layouts.

![Typing with the pop in and bottom up animations](docs/demo.gif)

- Five settings: pop in, bottom up, right to left, middle up, or none.
- Copy, paste, selection, autofill and the keyboard work as in any other text field, because the
  text is still edited and drawn by Compose's `BasicTextField` or by `EditText`.
- The cursor glides along while typing (Compose, and Android 10 or later for `EditText`).
- Works on Android 6.0 (API 23) and later.

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:animated-edit-text-compose:3.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:animated-edit-text:3.0.1")
}
```

You do not need to `exclude` anything. AppCompat, Compose and Kotlin are not part of these
libraries, they are only listed as dependencies. Gradle adds a single copy of each to your app, in
the newest version that anything in the app asks for.

## Compose

`AnimatedTextField` takes the same parameters as `BasicTextField`:

```kotlin
import com.alimuzaffar.lib.widgets.compose.AnimatedTextField
import com.alimuzaffar.lib.widgets.core.TextAnimation

val state = rememberTextFieldState()

AnimatedTextField(
    state = state,
    animation = TextAnimation.POP_IN,
    placeholder = { Text("Name") },
)
```

Use `AnimatedSecureTextField` for passwords.

## XML

`AnimatedEditText` is an `AppCompatEditText`:

```xml
<com.alimuzaffar.lib.widgets.AnimatedEditText
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:hint="Name"
    android:inputType="text"
    app:animationType="popIn" />
```

| Attribute | Values | Default |
| --- | --- | --- |
| `animationType` | `fromBottom`, `fromRight`, `fromMiddle`, `popIn`, `none` | `fromBottom` |
| `animateTextClear` | animate text out when the field becomes empty | `true` |
| `animateCursor` | make the cursor glide while typing | `true` |
| `textMask` | character to show instead of the text | `●` for passwords |

Fields with a mask are treated as passwords: you can paste into them, but not copy from them.

The library also has `TextDrawable`, to use text as a drawable, for example as a prefix.

## How it works

Changing the text size on every frame makes Android render, and cache, every character again at
every size. Instead, characters are rendered once to a bitmap, which is then moved or scaled:

1. When text is added, the field draws everything except the new characters.
2. The new characters are rendered to a bitmap from a small pool. For pop in there is a second one
   at half size, used up to half size, because scaling a bitmap down further than that looks rough.
3. When the animation ends, the field draws the characters itself and the bitmaps go back to the
   pool.

Bitmaps never get larger than the field and use one byte per pixel, or four for emoji and text in
several colors. This is in `animated-text-core`, which both libraries share.

## Upgrading from 2.x

- The minimum is now API 23, it was 14.
- `setText("")` empties the field right away. It used to do so after the animation.
- Text added anywhere animates, not only at the end. RTL and multiple lines are supported;
  `fromRight` comes in from the left for text such as Arabic.
- Emptying the field in any way animates the text out, not only `setText`.
- Fields with a `textMask` can no longer be copied from.

## Building

`./gradlew :sample-app:installDebug` installs the demo app, which shows the Compose and the XML version.

`./gradlew test` also saves the frames of each animation to `build/frames` in each module.
`./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

## More widgets

These share a Maven group and can be used together in one app.

- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [TickTock](https://github.com/alphamu/android-widget-ticktock): a ring that counts down or up.
- [FanMenu](https://github.com/alphamu/android-widget-fanmenu): a menu that opens like a fan.
- [ConnectPattern](https://github.com/alphamu/android-widget-connectpattern): dots to connect, like a lock screen pattern.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
