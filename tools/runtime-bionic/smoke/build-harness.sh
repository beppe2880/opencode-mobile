#!/usr/bin/env bash
# Builds the throwaway smoke-test APK that runs the staged payload under a real app UID.
#   build-harness.sh [abi]   (default x86_64; arm64-v8a for a phone)
# Signed with a key generated in the build directory; nothing is installed. Reads the payload from
# RUNTIME_BIONIC_OUT and writes under RUNTIME_BIONIC_BUILD/harness (see ../common.sh).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
abi="${1:-x86_64}"
# shellcheck source=../common.sh
source "$here/../common.sh"
payload="$out"
harness="$build/harness"
tools="$sdk/build-tools/36.0.0"
android_jar="$sdk/platforms/android-36/android.jar"

remove_owned "$harness/classes" "$harness/dex" "$harness/assets" "$harness/lib"
rm -f -- "$harness"/*.apk
mkdir -p "$harness/classes" "$harness/dex" "$harness/assets/smoke" "$harness/lib/$abi"
mapfile -t sources < <(find "$here/harness/src" -name '*.java')
javac --release 11 -classpath "$android_jar" -d "$harness/classes" "${sources[@]}"
mapfile -t classes < <(find "$harness/classes" -name '*.class')
bash "$tools/d8" --release --min-api 29 --lib "$android_jar" --output "$harness/dex" "${classes[@]}"
cp -r "$payload/assets/runtime" "$harness/assets/runtime"
cp "$here/smoke.js" "$here/device-run.sh" "$harness/assets/smoke/"
cp "$payload/jniLibs/$abi/"lib*.so "$harness/lib/$abi/"

"$tools/aapt2" link -o "$harness/unaligned.apk" --manifest "$here/harness/AndroidManifest.xml" -I "$android_jar" -A "$harness/assets"
(cd "$harness/dex" && zip -q "$harness/unaligned.apk" classes.dex)
(cd "$harness" && zip -q -r "$harness/unaligned.apk" "lib/$abi")
"$tools/zipalign" -P 16 -f 4 "$harness/unaligned.apk" "$harness/aligned.apk"

keystore="$harness/throwaway.keystore"
[[ -f "$keystore" ]] || keytool -genkeypair -keystore "$keystore" -storepass android -keypass android \
  -alias smoke -keyalg RSA -keysize 2048 -validity 30 -dname "CN=runtime smoke" >/dev/null 2>&1
bash "$tools/apksigner" sign --ks "$keystore" --ks-pass pass:android --out "$harness/runtime-smoke-$abi.apk" "$harness/aligned.apk"
rm -f -- "$harness/unaligned.apk" "$harness/aligned.apk"
echo "$harness/runtime-smoke-$abi.apk" >&2
