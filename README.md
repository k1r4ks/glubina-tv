# Glubina TV

A home screen for Android TV: a big slanted menu over a living underwater scene. The icon of the selected line shows up on the headphones of the character.

![The menu in motion](docs/demo.webp)

- **Quick to use.** Up and Down leaf through the menu, OK opens, Back returns. Fast presses are never queued.
- **HDMI inputs, apps and TV settings** in one list. Hold OK on an input to give it another port, hold OK on an app to open its system page.
- **A living background** drawn by the graphics chip: water, light rays, hair, bubbles. It follows the time of day.
- **Everything can be changed** in one text file: menu, words, colours, pictures, fonts, sounds. No programming, no rebuilding.
- **No ads, no accounts, no internet permission.** The app cannot go online at all.

| Day | Evening | Night |
| --- | --- | --- |
| ![](docs/menu-day.webp) | ![](docs/menu-evening.webp) | ![](docs/menu-night.webp) |

| Inputs | Apps | Another theme |
| --- | --- | --- |
| ![](docs/inputs.webp) | ![](docs/apps.webp) | ![](docs/theme-sunset.webp) |

## Install

You need a TV or a box with Android TV 8 or newer, a computer in the same network and `adb` from the [Android platform tools](https://developer.android.com/tools/releases/platform-tools).

1. On the TV open Settings, About, and press OK on "Build" seven times. Then switch on network (or USB) debugging in Developer options.
2. [Download the project](https://github.com/k1r4ks/glubina-tv/archive/refs/heads/main.zip), unpack it and open a terminal in its folder. The ready app is inside, `download/glubina-tv.apk`. You can also [take the app alone](https://github.com/k1r4ks/glubina-tv/raw/main/download/glubina-tv.apk) (1.3 MB).
3. Run the installer with the address of your TV. The first time the TV asks for permission, allow it.

```bash
install/install.sh 192.168.1.50 download/glubina-tv.apk
```

```powershell
powershell -ExecutionPolicy Bypass -File install\install.ps1 192.168.1.50 download\glubina-tv.apk
```

The installer remembers your current home screen. To go back, run it with `--undo` (`-Undo` in PowerShell). When you are done, switch debugging off.

Some newer TVs do not let other apps become the home screen. Glubina TV still works there as an ordinary app.

## Make it yours

Copy a folder with your files to the TV and press Home:

```bash
install/install.sh 192.168.1.50 --theme examples/sunset
```

The folder may hold a `config.json`, pictures, fonts and sounds. What is missing stays built-in. If there is a mistake in the config, the launcher says which line is wrong and starts with the built-in one.

To see the result without a TV, open the same menu in a browser (needs Python 3):

```bash
python3 preview/build.py examples/sunset
```

Every setting is described in **[docs/CUSTOMIZE.md](docs/CUSTOMIZE.md)**.

## Build

Open the folder in Android Studio, or:

```bash
./gradlew assembleRelease
```

There are no libraries, only the Android SDK, so the app can also be built without Gradle:

```bash
ANDROID_HOME=~/Android/Sdk tools/build-without-gradle.sh
```

GitHub builds the APK on every push, see the Actions tab. For updates to install over each other, all releases must be signed with one key. Create it with `keytool -genkeypair -keystore release.keystore -alias glubina -keyalg RSA -keysize 2048 -validity 12000` and add three repository secrets, `KEYSTORE_BASE64` (the file in base64), `KEYSTORE_PASSWORD` and `KEY_ALIAS`. After that, pushing a tag like `v1.1.0` creates a release with the APK attached. Never commit the key itself.

## What is where

| Folder | |
| --- | --- |
| `app/src/main/assets` | config, background, icons, fonts, sounds, shaders |
| `app/src/main/java/tv/glubina/home` | the code |
| `docs` | how to customise, pictures for this page |
| `download` | the ready app, version 1.0.0 |
| `examples` | ready themes |
| `install` | installers for Windows, macOS and Linux |
| `preview` | the same menu in a browser |
| `tools` | drawing of the icons, building without Gradle |

| File | |
| --- | --- |
| `Menu.java` | the menu: input, movement, drawing |
| `Icons.java` | the icons and how each one moves |
| `Water.java` | the background |
| `Config.java` | reads `config.json` |
| `HomeActivity.java` | connects the menu to the TV |
| `Apps.java`, `Inputs.java`, `Sounds.java`, `Files.java` | installed apps, HDMI ports, sounds, replaced files |
| `Motion.java`, `Labels.java`, `HomeView.java`, `Item.java`, `Folder.java` | springs and transitions, ready-made lettering, frames, data |

## Good to know

- Developed on a Sony BRAVIA KD-43XH8077 with Android TV 10. If something is off on your TV, [open an issue](https://github.com/k1r4ks/glubina-tv/issues) with its model and Android version.
- If the TV is too slow for the background, the launcher lowers its resolution and in the end shows a still picture. The same can be switched on by hand: Settings, Light mode.
- Names of other companies and apps in the menu only say what a line opens. The project is not connected with them.

## Licence

The code, icons, sounds and the background are under the [MIT licence](LICENSE): do what you like, keep the copyright notice. The background was made by the author with ChatGPT. The fonts [Oswald](app/src/main/assets/fonts/LICENSE-Oswald.txt) and [Inter](app/src/main/assets/fonts/LICENSE-Inter.txt) are under the SIL Open Font License.
