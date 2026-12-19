E=${ANDROID_SERIAL:-emulator-5554}
S=$(cd "$(dirname "$0")" && pwd)
st() { adb -s $E shell am broadcast -n io.github.bisak.finevolume/.ConfigReceiver "$@" | sed -n 's/.*data="\(.*\)"/\1/p'; }
lv() { st | sed -E 's/.*level=([0-9]+).*/\1/'; }
logs() { adb -s $E logcat -d -s FineVolume FVTone | sed -E 's/^[0-9-]+ ([0-9:.]+) +[0-9]+ +[0-9]+ . /\1 /' | grep -v "^-----" | tail -${1:-14}; }
downs() { adb -s $E logcat -d -s FineVolume | grep "action 0" | sed -E 's/.*key ([0-9]+) action 0 taken ([a-z]+).*/\1:\2/' | tr '\n' ' '; }
ups() { adb -s $E logcat -d -s FineVolume | grep "key 24 action" | sed -E 's/.*action ([01]) taken ([a-z]+).*/\1:\2/' | tr '\n' ' '; }
keys() { "$S/keys.sh" $E "$1" >/dev/null; }
tap() { case $1 in up) echo "d115 w60 u115 w${2:-500}";; down) echo "d114 w60 u114 w${2:-500}";; esac; }
tone() { adb -s $E shell am start-foreground-service -n io.github.bisak.finevolume.tone/.ToneService "$@" >/dev/null; }
tone_off() { adb -s $E shell am force-stop io.github.bisak.finevolume.tone; }
wake() { adb -s $E shell 'input keyevent 224; wm dismiss-keyguard'; sleep 1; }
one() { adb -s $E logcat -c; keys "$(tap up 900)"; downs; }
mid() { local l=$(lv); while [ "$l" -gt 8 ]; do keys "$(tap down 300)"; l=$(lv); done; while [ "$l" -lt 6 ]; do keys "$(tap up 300)"; l=$(lv); done; }
picture() { adb -s $E shell "content insert --uri content://media/external/images/media --bind _display_name:s:Screenshot_fv_$RANDOM.png --bind mime_type:s:image/png --bind relative_path:s:Pictures/Screenshots"; }
check() { if [ "$2" = "$3" ]; then echo "PASS  $1 ($2)"; else echo "FAIL  $1: got $2, expected $3"; failed=1; fi; }
