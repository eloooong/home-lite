# Home Lite

Home Lite is an offline, glass-inspired Android TV launcher developed after customizing a TV with [CleanYourTV](https://github.com/Gathin23/cleanyourtv). It has a dark crimson and midnight wallpaper, a clock and date, a floating app dock and a shared moving glass lens that responds to the remote.

![Home Lite on a physical Android 9 TV](docs/home.png)

## Features

- App banners from the apps installed on the TV, with Netflix, YouTube, Spotify and Play Store prioritized when available.
- A four-slot paged dock, with a two-column layout for narrow displays.
- D-pad focus transitions with a raised tile, specular reflections, a moving focus lens and app-colored ambient lighting. The visual treatment uses a softened wallpaper sample and native Canvas shaders.
- Inputs, Wi-Fi and system settings buttons, an available-memory readout and a best-effort background app cleanup button.
- No media player, ads, analytics, background services or Internet permission.

### Remote controls

| Control | Action |
|---|---|
| Left / Right | Move across app tiles. At the ends, move to the previous or next page of installed TV apps. |
| Up | Move from the dock to the controls. |
| Down | Return to the dock from the controls, or open All apps from the dock. |
| OK | Open the selected app or control. |
| Hold OK on an app | Open its Android app information page. |
| Hold OK on Settings | Open the All apps list. |

## Build from source

Requirements are JDK 17, Android SDK Platform 34 and Android SDK Build Tools 34.0.0. The app targets Android 8.0 (API 26) or later.

Open the project with Android Studio and select Build APK, or run the Gradle wrapper:

```sh
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`. The Gradle APK is under `app/build/outputs/apk/debug/`.

The standalone Python 3 build script uses the same Android SDK tools and avoids downloading Gradle dependencies. With `JAVA_HOME` and `ANDROID_HOME` pointing to the installed SDKs:

```sh
python build.py
```

This produces `build/home-lite.apk`, signed with a locally generated debug key. Keep the key for subsequent updates. The optional command-line flags shown in `python build.py --help` support alternative SDK locations, Eclipse's Java compiler and an existing keystore.

## Install and try

Enable Android TV developer options and ADB debugging, then connect from a computer on the same network. For an APK built with the standalone script:

```sh
adb connect TV_IP:5555
adb install -r build/home-lite.apk
adb shell am start -n com.eloooong.homelite/.MainActivity
```

Confirm the app opens and that remote navigation works. If you want to use it as the default home screen, select Home Lite in your TV's launcher settings where supported, or use Android's home-activity command:

```sh
adb shell cmd package set-home-activity --user 0 com.eloooong.homelite/.MainActivity
```

Home Lite is its own application. Keep your existing launcher installed for rollback, and select it again in your TV's home app settings before removing Home Lite. The app does not debloat, disable packages or change firmware. For model-specific debloat guidance, use CleanYourTV's documented tools and lists.

## Real-device testing

| Device | OS | Tests |
|---|---|---|
| TPV FHD Android TV (gotanda, PTM5.200218.914), 1280 × 720 | Android TV 9 | Source build installed and opened, app dock and glass focus, D-pad navigation, HDMI and composite input menu enumeration |

The standalone Android SDK build was verified on Windows and the resulting APK was tested on the physical TV. The Gradle project is included for standard Android development.

### Limitations

- TV inputs depend on firmware support for Android's TV Input Framework and the installed Live TV handler. The input picker was tested, but switching each physical source was not verified.
- Android 14 and later restrict background-process cleanup by third-party applications. Clear apps is best-effort and does not force stop apps or uninstall anything.
- The narrower layout and newer Android versions have not yet been tested on physical devices.
- Home Lite began as a locally customized launcher. This public version is a clean, standalone implementation of that design using the same wallpaper, navigation icons and animated glass effect.

## Credits and license

- Inspired by [CleanYourTV](https://github.com/Gathin23/cleanyourtv), originally developed by Gathin and its contributors. The MIT license attribution is retained.
- Outfit is licensed under the SIL Open Font License. See [FONT-LICENSE-OFL.txt](FONT-LICENSE-OFL.txt).
- The bundled abstract wallpaper was generated for this project using OpenAI ImageGen.
- Installed app banners and names are supplied by the respective installed Android apps. Product marks belong to their respective owners.

Home Lite source and original assets are available under the [MIT license](LICENSE), with the separate font license noted above.
