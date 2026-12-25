# Customising Glubina TV

There are two ways to change something.

**On the TV, without rebuilding.** Put your files into a folder on the computer and copy it with `install/install.sh TV-ADDRESS --theme FOLDER` (`install.ps1 TV-ADDRESS -Theme FOLDER` on Windows). The files land in `Android/data/tv.glubina.home/files` on the TV and win over the built-in ones. To return to the original look, delete them there.

**In the source.** Change the files in `app/src/main/assets` and build the app.

Both ways use the same names and folders. The file that controls everything is `config.json`. Every section in it is optional except `menu`; what is missing keeps its built-in value. Comments with `//` are allowed. The complete built-in file is [app/src/main/assets/config.json](../app/src/main/assets/config.json), a small one is [examples/sunset/config.json](../examples/sunset/config.json).

Check the result in a browser: `python3 preview/build.py FOLDER`, then open `preview/index.html`.

## Menu

```json
"start": 2,
"menu": [
  { "type": "app", "title": "Films", "subtitle": "Opens in Kodi", "icon": "tv", "packages": ["org.xbmc.kodi"] }
]
```

`start` is the line selected at the beginning, counted from 1. Up to six lines fit on the screen at once; a longer menu scrolls.

Every line has a `type` and a `title`. The rest can be left out:

| Key | Meaning |
| --- | --- |
| `subtitle` | the note under the selected line |
| `icon` | a built-in icon or an image file, see below |
| `motion` | how an image file appears: `wipe`, `drop`, `spin` or `pop` |
| `slant` | slant of the letters, `-0.24` by default |
| `spacing` | space between the letters, `-2` by default |
| `tilt` | extra tilt of the line in degrees, `0` by default |

| Type | What it does | Its own keys |
| --- | --- | --- |
| `app` | starts an app | `packages`: one package name or several, the first installed one is started |
| `hdmi` | switches to an HDMI port | `port`: number of the port; `id`: a name under which the port chosen with a long press is remembered |
| `folder` | opens another list | `items`: lines, `layout` |
| `apps` | everything installed on the TV | `layout` |
| `settings` | opens a settings screen | `action`: an [Android settings action](https://developer.android.com/reference/android/provider/Settings), for example `android.settings.WIFI_SETTINGS`; without it, all settings. Screens the TV does not have are hidden |
| `link` | opens a link | `url` |
| `switch` | flips a setting of the launcher | `switch`: `sounds` or `light` |

Layouts: `poster` shows the whole list, `ports` has big port numbers on the left, `fan` is a long scrolling list, `wheel` scrolls with a gear behind it. For the first screen `layout` is written at the top level of the config.

To find the package name of an app: `adb shell pm list packages`.

### List of apps

```json
"apps": {
  "org.xbmc.kodi": { "title": "Kodi", "subtitle": "Films", "icon": "tv" },
  "com.example.junk": { "hidden": true }
}
```

Changes how an app looks in the `apps` list or hides it there. Apps that are not mentioned appear under their own name and icon.

## Icons

Built-in: `play`, `globe`, `hdmi`, `gamepad`, `joystick`, `grid`, `gear`, `home`, `frame`, `photo`, `music`, `record`, `help`, `clock`, `bell`, `antenna`, `speaker`, `tv`, `bolt`, `sliders`, `voice`, `shop`.

Your own: any PNG, WebP or JPEG, for example `"icon": "icons/cup.png"`. A square picture of 256 to 512 pixels with a transparent background works best.

To redraw a built-in icon, replace its sprites in `icons/`. They are produced by `tools/icons.js`; the movement of each icon is in `Icons.java`.

## Colours

```json
"colors": { "ink": "#220B33", "sky": "#FFC56B" }
```

| Name | Where |
| --- | --- |
| `ink` | dark parts: letters on the plate, notes, messages |
| `deep`, `electric` | the wave between lists and the opening screen |
| `sky` | ordinary lines; `skyDay` and `skyNight` replace it by day and at night |
| `shadow` | shadow under the letters |
| `white`, `red`, `edge` | parts of the selected plate |
| `glow` | rings around the headphones, light on the icons |
| `iconInk`, `iconAccent` | the two colours of the built-in icons |

## Background

```json
"background": { "image": "background/my.webp", "motionMap": null, "daylight": true, "bubbles": true, "rays": 1.0, "fps": 30 },
"badge": { "x": 1450, "y": 500, "width": 200, "height": 200, "slope": 0 }
```

- `image`: a 16:9 picture, 1920 x 1080 or larger. Keep the left half calm, the menu is there.
- `motionMap`: says which parts of the picture move, see below. Without it the picture only follows the menu a little.
- `daylight`: change the light with the time of day.
- `bubbles`, `rays`: bubbles on or off, strength of the light rays, `0` for none.
- `fps`: up to 60. On most TVs 30 is better: it leaves the graphics chip free for the menu.

`badge` is the round place on the picture where the icon appears: its centre and size on a 1920 x 1080 sheet, and `slope`, how much its horizontal lines go down to the right. `"badge": null` hides the icons.

### Motion map

An image twice as wide as the picture's proportions, for example 1672 x 470, black where nothing special happens.

| Half | Channel | Meaning |
| --- | --- | --- |
| left | red | stands still: the character, hard shapes |
| left | green | sways like hair |
| left | blue | swings like a cable |
| right | red | ripples like the surface of water |

Blur the edges a little, otherwise a seam shows. Save it without losses. The built-in one is `background/motion.webp`.

The movement itself is in `shaders/water.frag`, the bubbles in `shaders/bubbles.vert` and `shaders/bubbles.frag`. These files can be replaced on the TV too.

## Clock

```json
"language": "en",
"clock": { "time": "h:mm a", "weekday": "EEEE", "date": "MMMM d", "moon": true }
```

The patterns are those of [SimpleDateFormat](https://developer.android.com/reference/java/text/SimpleDateFormat). The moon shows the real phase. `"clock": null` removes the clock.

## Fonts

```json
"fonts": { "title": "fonts/title.ttf", "text": "fonts/text.ttf", "capitals": true }
```

TTF or OTF. The menu is designed for a narrow bold `title` font. The built-in fonts cover Latin, Greek and Cyrillic.

## Sounds

```json
"sounds": { "volume": 0.7, "ok": "sounds/click.ogg", "move": ["sounds/a.ogg", "sounds/b.ogg"], "boot": [] }
```

Events: `boot`, `move`, `ok` (a list opens), `open` (an app starts), `back`, `edge` (nowhere to go). Several files are played in turn, an empty list means silence. OGG, WAV or MP3, best under half a second.

## Words

Everything the launcher says is in the `text` section, so it can be translated without touching the code. Titles and subtitles of the lines are in `menu`. Keep `%d` and `%s`: numbers and names are put there. Set `language` too, it is used for the date and for capital letters.

## Everything else

- `speed`: speed of all movements, `1.0` by default, from `0.25` to `4`.
- `hints`: `false` hides the line with keys at the bottom.
- Positions of the lines: `Section.place` in `Menu.java`. Shape of the selected plate: `shape` and `seed` there. The browser preview has the same numbers in `preview/src/menu.js`; change both.
- Name of the app and its banner: `app/src/main/res`.
