#!/bin/bash
# Emulator regression suite for Fine Volume. Needs a running emulator: ANDROID_SERIAL=emulator-5554 scripts/test/suite.sh
. "$(dirname "$0")/lib.sh"
cd "$S/../.."
case $E in
    emulator-*) ;;
    *) echo "The suite changes system settings and the volume. Run it on an emulator only." >&2; exit 1 ;;
esac
adb -s $E uninstall io.github.bisak.finevolume >/dev/null 2>&1
adb -s $E shell 'settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0' >/dev/null
ANDROID_SERIAL=$E scripts/setup.sh app/build/outputs/apk/debug/app-debug.apk | tail -2
check "S0 setup script from a clean install starts the service" "$(st | sed -E 's/.*(service=[a-z]+).*/\1/')" "service=true"
adb -s $E install -r tone/build/outputs/apk/debug/tone-debug.apk >/dev/null
adb -s $E shell 'pm grant io.github.bisak.finevolume.tone android.permission.POST_NOTIFICATIONS; setprop log.tag.FineVolume DEBUG'
st --ei system_step 5 >/dev/null; tone_off; wake; adb -s $E shell input keyevent 3; sleep 2
mid; L=$(lv); adb -s $E logcat -c
keys "$(tap up) $(tap up) $(tap down)"; check "S1 taps up,up,down move +2" "$(lv)" "$((L+2))"
keys "d114 w2500 u114 w600"; check "S2a hold down reaches 0" "$(lv)" "0"
keys "d115 w2500 u115 w600"; check "S2b hold up stops at the hold ceiling" "$(lv)" "3"
keys "$(tap up)"; L=$(lv); keys "d115 w150 d114 w1200 u114 w30 u115 w600"; check "S3 both buttons together change nothing" "$(lv)" "$L"
adb -s $E emu gsm call 5551234 >/dev/null; sleep 6
check "S4a ringing: the phone handles the button before Fine Volume" "$(one)" ""
adb -s $E emu gsm accept 5551234 >/dev/null; sleep 4
check "S4b in a call: button left to the phone" "$(one)" "24:false "
adb -s $E emu gsm cancel 5551234 >/dev/null; sleep 4; wake; adb -s $E shell input keyevent 3; sleep 1
check "S4c after the call: button taken again" "$(one)" "24:true "
for u in alarm ring voice; do tone --es usage $u; sleep 3; check "S5 $u sounding: button left to the phone" "$(one)" "24:false "; done
for u in notification media; do tone --es usage $u; sleep 3; check "S5 $u sounding: button taken" "$(one)" "24:true "; done
tone_off; sleep 2
st --es skipped com.android.settings >/dev/null
adb -s $E shell am start -n com.android.settings/.Settings >/dev/null; sleep 4
check "S7a app on the skip list in front: left to the phone" "$(one)" "24:false "
adb -s $E shell input keyevent 223; sleep 3; wake; sleep 2
check "S8 same app after screen off and on: left to the phone" "$(one)" "24:false "
adb -s $E shell input keyevent 3; sleep 3
check "S7b home screen: taken" "$(one)" "24:true "
adb -s $E shell am start -a android.media.action.STILL_IMAGE_CAMERA >/dev/null 2>&1; sleep 6
check "S7c camera in front (default list): left to the phone" "$(one)" "24:false "
adb -s $E shell input keyevent 3; sleep 2; st --es skipped "," >/dev/null
mid; tone; sleep 3; adb -s $E logcat -c; adb -s $E shell input keyevent 223; sleep 6
check "S9 screen off with music: buttons taken" "$(logs 5 | grep -c 'buttons taken')" "1"
L=$(lv); keys "$(tap up 700) $(tap up 700) $(tap down 700)"; check "S9a screen off: up,up,down moves +2" "$(lv)" "$((L+2))"
L=$(lv); tone --ei set_level $((L+5)); sleep 3; check "S10 outside change of one phone step stays" "$(lv)" "$((L+5))"
keys "$(tap down 700)"; check "S10b next press steps from the new level" "$(lv)" "$((L+3))"
adb -s $E shell cmd media_session dispatch pause; sleep 1
L=$(lv); keys "$(tap down 300)"; check "S9b press just after a pause is not lost" "$(lv)" "$((L-2))"
check "S13 pause reached the player while Fine Volume held the buttons" "$(logs 12 | grep -c 'pause received')" "1"
sleep 7; check "S9c buttons released after 5 s of silence" "$(logs 12 | grep -c 'buttons released')" "1"
adb -s $E shell cmd media_session dispatch play; sleep 5
L=$(lv); keys "$(tap up 700)"; check "S9d playing again: fine step again" "$(lv)" "$((L+2))"
tone --es usage alarm; sleep 4; adb -s $E logcat -c
keys "$(tap up 700)"; check "S9e alarm with the screen off: buttons released" "$(adb -s $E shell dumpsys media_session | grep -c 'FineVolume io.github')" "0"
tone_off; wake; adb -s $E shell input keyevent 3; sleep 1
mid; adb -s $E shell cmd notification set_dnd none; sleep 2
adb -s $E logcat -c; keys "$(tap up 900)"; check "S11 refused change is noticed" "$(logs 6 | grep -c 'did not accept')" "1"
check "S11a next press is left to the phone" "$(one)" "24:false "
adb -s $E shell cmd notification set_dnd off; sleep 16
L=$(lv); check "S11b after the pause the button is taken again" "$(one)" "24:true "; check "S11c and moves by the fine step" "$(lv)" "$((L+2))"
adb -s $E shell cmd notification disallow_listener io.github.bisak.finevolume/io.github.bisak.finevolume.SessionAccess >/dev/null 2>&1
tone --ez remote true; sleep 3; adb -s $E logcat -c; keys "$(tap up 900)"
check "S12a cast-like session, no access: button taken (known limit)" "$(downs)" "24:true "
adb -s $E shell cmd notification allow_listener io.github.bisak.finevolume/io.github.bisak.finevolume.SessionAccess; sleep 3
adb -s $E logcat -c; keys "$(tap up 900)"
check "S12b cast-like session, with access: left to the phone" "$(downs)" "24:false "
check "S12c the cast app got the press" "$([ $(logs 8 | grep -c "remote volume adjust 1") -ge 1 ] && echo yes)" "yes"
tone; sleep 3; L=$(lv); check "S12d ordinary player, with access: taken" "$(one)" "24:true "
tone_off
wake; adb -s $E shell input keyevent 3; sleep 2; mid
tone; sleep 3; adb -s $E logcat -c; adb -s $E shell input keyevent 223; sleep 6
tone --ez next_track true; sleep 2
keys "$(tap up 900)"; L=$(lv); keys "$(tap up 900)"
check "T1 another player went first with the screen off: second press is fine again" "$(lv)" "$((L+2))"
tone_off; wake; adb -s $E shell input keyevent 3; sleep 2; mid
( "$S/keys.sh" $E "d115 w3000 u115 w500" >/dev/null ) &
sleep 5; adb -s $E shell input keyevent 223; wait; sleep 2
wake; adb -s $E shell input keyevent 3; sleep 1
tone --es usage voice --ei mode 3; sleep 3; adb -s $E logcat -c
keys "$(tap up 900)"; check "T2 screen went off during a hold, next press in a call: down and up go to the phone" "$(ups)" "0:false 1:false "
tone_off; sleep 2
st --es skipped com.android.settings >/dev/null
adb -s $E shell am start -n com.android.settings/.Settings >/dev/null 2>&1; sleep 4
adb -s $E install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null; sleep 10; adb -s $E logcat -c
keys "$(tap up 900)"; check "T3 service restarted with a skipped app in front: press left to the phone" "$(ups)" "0:false 1:false "
adb -s $E shell input keyevent 3; sleep 2; st --es skipped "," >/dev/null
adb -s $E shell settings put global power_button_long_press 1; sleep 1; mid
adb -s $E logcat -c; L=$(lv); keys "d115 w40 d116 w900 u115 w30 u116 w2500"
check "T4 volume up with the power button opens the power menu: change undone" "$(lv) $(logs 12 | grep -c 'press undone')" "$L 1"
adb -s $E shell 'input keyevent 4; settings delete global power_button_long_press' >/dev/null; sleep 1
mid; L=$(lv); ( keys "d114 w60 u114 w4000" ) & sleep 4.2; picture; wait; sleep 1
check "T5a volume down, then a new picture is saved (a screenshot): change undone" "$(lv)" "$L"
L=$(lv); ( keys "d115 w60 u115 w4000" ) & sleep 4.2; picture; wait; sleep 1
check "T5b volume up, then a new picture is saved: change stays" "$(lv)" "$((L+2))"
mid; ( keys "d114 w1500 u114 w4000" ) & sleep 5.7; picture; wait; sleep 1
check "T5c long hold down, then a new picture is saved: the volume is not raised again" "$(lv)" "0"
adb -s $E shell "content delete --uri content://media/external/images/media --where \"_display_name LIKE 'Screenshot_fv_%'\"" >/dev/null
check "no crash of the app" "$(adb -s $E logcat -d -b crash | grep -c finevolume)" "0"
exit ${failed:-0}
