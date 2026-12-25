# Tools

- `build-without-gradle.sh` builds the APK with the Android SDK and a JDK only.
- `align.py` replaces `zipalign` where it is missing.
- `icons.js` draws the built-in icons: `npm install playwright sharp && npx playwright install chromium && node tools/icons.js`.
