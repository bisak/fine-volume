#!/bin/sh
set -eu

package=io.github.bisak.finevolume
service=$package/$package.KeyService
cast_access=$package/$package.SessionAccess

usage() {
    echo "Usage: setup.sh [--cast] [path/to/fine-volume.apk]"
    echo "Installs the app if a file is given, then gives Fine Volume everything it needs and turns it on."
    echo "--cast also gives notification access, so that the buttons keep the cast volume while you cast."
    echo "Set ANDROID_SERIAL to choose a phone when more than one is connected."
}

cast=no
apk=
for arg in "$@"; do
    case $arg in
        -h|--help) usage; exit 0 ;;
        --cast) cast=yes ;;
        *) apk=$arg ;;
    esac
done

state() {
    adb shell am broadcast -n "$package/.ConfigReceiver" | sed -n 's/.*data="\(.*\)"/\1/p'
}

if [ -n "$apk" ]; then
    adb install -r "$apk"
fi

adb shell pm grant "$package" android.permission.WRITE_SECURE_SETTINGS

for op in CONTROL_AUDIO_PARTIAL CONTROL_AUDIO RUN_ANY_IN_BACKGROUND GET_USAGE_STATS; do
    adb shell appops set "$package" "$op" allow || echo "This Android version has no $op setting. Skipped."
done
adb shell appops set "$package" AUTO_REVOKE_PERMISSIONS_IF_UNUSED ignore || true
adb shell dumpsys deviceidle whitelist "+$package" > /dev/null

if [ "$cast" = yes ]; then
    adb shell cmd notification allow_listener "$cast_access"
fi

tries=0
until state | grep -q "service=true"; do
    tries=$((tries + 1))
    if [ "$tries" -gt 10 ]; then
        echo "The Fine Volume service did not start. Open Fine Volume on the phone and tap Turn on." >&2
        exit 1
    fi
    on=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
    case ":$on:" in
        *":$service:"*) ;;
        ::|:null:) adb shell settings put secure enabled_accessibility_services "$service" ;;
        *) adb shell settings put secure enabled_accessibility_services "$on:$service" ;;
    esac
    adb shell settings put secure accessibility_enabled 1
    sleep 2
done

state
echo "Fine Volume is set up. Press a volume button to try it."
