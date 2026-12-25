#!/usr/bin/env bash
# Installs Glubina TV over the network and makes it the home screen.
#   install/install.sh 192.168.1.50 download/glubina-tv.apk
#   install/install.sh 192.168.1.50 --theme examples/sunset   copy your config, pictures, sounds
#   install/install.sh 192.168.1.50 --undo                    bring the previous home screen back
# Needs adb from the Android platform tools and network debugging switched on in the TV.
set -euo pipefail
PKG=tv.glubina.home
NAME=$PKG/.HomeActivity
TV=${1:?usage: install.sh TV-ADDRESS APK | --theme FOLDER | --undo}
WHAT=${2:?usage: install.sh TV-ADDRESS APK | --theme FOLDER | --undo}
SAVED="$(cd "$(dirname "$0")" && pwd)/previous-home.txt"
case "$TV" in *:*) ;; *) TV=$TV:5555 ;; esac

adb connect "$TV" | grep -E 'connected to' || { echo "No connection to $TV. Is network debugging on? Did you allow it on the TV?"; exit 1; }
sh_tv() { adb -s "$TV" shell "$1" | tr -d '\r'; }
home_now() { sh_tv 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' | tail -1; }
set_home() { sh_tv "cmd package set-home-activity --user 0 $1" >/dev/null; sleep 1; [ "$(home_now)" = "$1" ]; }

if [ "$WHAT" = --undo ]; then
  OLD=$(cat "$SAVED" 2>/dev/null || true)
  if [ -n "$OLD" ]; then set_home "$OLD" || echo "Could not switch back to $OLD, the TV will ask which home screen to use."; fi
  adb -s "$TV" uninstall $PKG
  sh_tv 'input keyevent KEYCODE_HOME' >/dev/null
  echo "Glubina TV is removed."
  exit
fi

if [ "$WHAT" = --theme ]; then
  FOLDER=${3:?which folder?}
  [ -f "$FOLDER/config.json" ] || echo "Note: there is no config.json in $FOLDER, the menu stays as it is."
  sh_tv "mkdir -p /sdcard/Android/data/$PKG/files" >/dev/null
  adb -s "$TV" push "$FOLDER/." "/sdcard/Android/data/$PKG/files/"
  sh_tv "am force-stop $PKG" >/dev/null
  sh_tv 'input keyevent KEYCODE_HOME' >/dev/null
  echo "Copied. The TV shows the new look now."
  exit
fi

[ -f "$WHAT" ] || { echo "There is no file $WHAT"; exit 1; }
NOW=$(home_now)
case "$NOW" in "$NAME"|android/*|'') ;; *) echo "$NOW" > "$SAVED"; echo "Your home screen now: $NOW" ;; esac
adb -s "$TV" install -r "$WHAT"
sh_tv "am start -W -n $NAME" >/dev/null
sleep 4
if [ -z "$(sh_tv "pidof $PKG")" ]; then
  echo "The launcher did not start, the home screen was not changed. Last errors:"
  sh_tv 'logcat -d -b crash -t 40'
  exit 1
fi
if set_home "$NAME"; then
  sh_tv 'input keyevent KEYCODE_HOME' >/dev/null
  echo "Done. Glubina TV is the home screen now. To go back: install/install.sh ${TV%:*} --undo"
else
  echo "Installed, but this TV does not let adb change the home screen. Press Home and choose Glubina TV if the TV asks."
fi
