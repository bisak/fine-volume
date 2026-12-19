#!/bin/sh
set -eu

cd "$(dirname "$0")/.."

if [ -z "${FINE_VOLUME_SIGNING:-}" ] && [ ! -f signing.properties ]; then
    echo "Set FINE_VOLUME_SIGNING to the path of signing.properties." >&2
    exit 1
fi

version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
./gradlew clean
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease

mkdir -p build/release
apk="build/release/fine-volume-$version.apk"
cp app/build/outputs/apk/release/app-release.apk "$apk"
cp scripts/setup.sh build/release/setup.sh
(cd build/release && shasum -a 256 "fine-volume-$version.apk" > "fine-volume-$version.apk.sha256")

echo "Built $apk"
cat "$apk.sha256"
