#!/usr/bin/env bash
# Every screen a reader can reach, in the order they reach it.
set -u
adb install -r app-debug.apk || exit 1

W=$(adb shell wm size | sed 's/.*: //' | cut -dx -f1)
H=$(adb shell wm size | sed 's/.*: //' | cut -dx -f2)
echo "screen ${W}x${H}"

shot() {
  sleep 2
  adb exec-out screencap -p > "shots/$1.png"
  echo "took $1"
}

adb shell am force-stop dev.noah.waqt
adb shell am start -n dev.noah.waqt/.MainActivity
sleep 8
shot 01-library-grid

adb shell input tap $((W * 22 / 100)) $((H * 10 / 100))
shot 02-films-tab

adb shell am start -n dev.noah.waqt/.BookActivity --es slug a-christmas-carol
sleep 5
shot 03-book-screen

adb shell am start -n dev.noah.waqt/.ReaderActivity --es slug a-christmas-carol --ei chapter 0
sleep 12
shot 04-reader

adb shell am start -n dev.noah.waqt/.PlayerActivity --es slug a-christmas-carol
sleep 12
shot 05-player

adb shell am start -n dev.noah.waqt/.FilmActivity --es slug meditations
sleep 15
shot 06-film
