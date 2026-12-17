#!/usr/bin/env bash
# Focused on-device smoke test of the staged payload.
#
#   device.sh shell   adb shell UID and SELinux domain (shell). Libraries and assets live in
#                     /data/local/tmp/457-proot. Proves layout, extraction and startup only.
#   device.sh app     Installs the test-only probe APK (smoke/probe, targetSdk 36, code-less,
#                     debuggable, extractNativeLibs) and runs start.sh with run-as, i.e. in the
#                     app's untrusted_app domain with the libraries in nativeLibraryDir and the
#                     runtime in the app's private files directory. run-as is not forked from
#                     zygote, so the app seccomp filter and process lifecycle still differ from
#                     a real companion service.
#
# Uses a random per-run password that is never printed and adb forward (never reverse).
# Closing stdin stops the service. Environment: ANDROID_SERIAL (required), RUNTIME_PROOT_OUT (see lib.sh),
# SMOKE_PUSH=0 to reuse the pushed or installed payload (warm start), SMOKE_KEEP=1 to keep
# device files, SMOKE_DEBUG=1 to print API responses.
set -euo pipefail
source "$(dirname "$0")/../lib.sh"
require adb jq curl python3
: "${ANDROID_SERIAL:?set ANDROID_SERIAL to the dedicated emulator}"

mode=${1:?usage: device.sh <shell|app>}
case "$(adb shell uname -m | tr -d '\r')" in
  x86_64) abi=x86_64 ;;
  aarch64) abi=arm64-v8a ;;
  *) die "unsupported device CPU" ;;
esac
[[ -d $PAYLOAD_DIR/jniLibs/$abi ]] || die "payload for $abi not staged in $PAYLOAD_DIR"

pkg=io.github.beppe2880.opencodemobile.prootprobe
local_tmp=$(mktemp -d "${TMPDIR:-/tmp}/runtime-proot-smoke.XXXXXX")

case $mode in
  shell)
    base=/data/local/tmp/457-proot
    lib="$base/lib"
    as_target() { adb shell "$1"; }
    write_file() { adb push -q "$1" "$2"; }
    ;;
  app)
    base=/data/user/0/$pkg/files/457-proot
    as_target() { adb shell "run-as $pkg sh -c 'umask 077; $1'"; }
    # adb exec-in can return before the remote write completes: wait for the full size.
    write_file() {
      local size
      size=$(stat -c %s "$1")
      adb exec-in run-as "$pkg" sh -c "umask 077; cat > '$2'" <"$1"
      timeout 120 bash -c "until [[ \$(adb shell run-as $pkg stat -c %s '$2' | tr -d '\r') == $size ]]; do sleep 0.2; done" ||
        die "copy to $2 did not complete"
    }
    ;;
  *) die "unknown mode $mode" ;;
esac

adb_pid=""
forward=""
cleanup() {
  exec 3>&- 2>/dev/null || true
  [[ -n $adb_pid ]] && kill "$adb_pid" 2>/dev/null || true
  [[ -n $forward ]] && adb forward --remove "tcp:$forward" 2>/dev/null || true
  as_target "rm -f $base/env" >/dev/null 2>&1 || true
  rm -rf "$local_tmp"
}
trap cleanup EXIT

build_probe() {
  local sdk=${ANDROID_HOME:-$HOME/Android/Sdk} tools apk="$local_tmp/probe"
  tools=$(ls -d "$sdk"/build-tools/36.* | sort -V | tail -n 1)
  [[ -f $sdk/platforms/android-36/android.jar ]] || die "missing platforms/android-36"
  "$tools/aapt2" link --manifest "$RUNTIME_PROOT_DIR/smoke/probe/AndroidManifest.xml" \
    -I "$sdk/platforms/android-36/android.jar" -o "$apk-unaligned.apk"
  python3 - "$apk-unaligned.apk" "$PAYLOAD_DIR/jniLibs" <<'EOF'
import os, sys, zipfile
apk, root = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as z:
    for abi in sorted(os.listdir(root)):
        for name in sorted(os.listdir(os.path.join(root, abi))):
            z.write(os.path.join(root, abi, name), f"lib/{abi}/{name}")
EOF
  "$tools/zipalign" -f -P 16 4 "$apk-unaligned.apk" "$apk.apk"
  # The Android SDK debug key (public default password) signs this test-only package.
  bash "$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
    --key-pass pass:android --ks-key-alias androiddebugkey "$apk.apk"
  adb install -r -t "$apk.apk" >/dev/null
}

if [[ ${SMOKE_PUSH:-1} == 1 ]]; then
  if [[ $mode == shell ]]; then
    adb shell "rm -rf $base && mkdir -p $lib $base/runtime $base/home $base/tmp $base/ws"
    adb push -q "$PAYLOAD_DIR/jniLibs/$abi/." "$lib/"
    adb shell "chmod 0755 $lib/*.so"
    adb push -q "$PAYLOAD_DIR/assets/runtime/." "$base/runtime/"
  else
    build_probe
    as_target "rm -rf $base && mkdir -p $base/runtime/licenses $base/home $base/tmp $base/ws"
    mapfile -t files < <(cd "$PAYLOAD_DIR/assets/runtime" && find . -type f -printf '%P\n')
    for file in "${files[@]}"; do
      write_file "$PAYLOAD_DIR/assets/runtime/$file" "$base/runtime/$file"
    done
  fi
fi
if [[ $mode == app ]]; then
  # The probe has no components, so its UID never leaves the background firewall chains and
  # even loopback connections to it are dropped. A real companion runs a foreground service;
  # this test-only allowlist stands in for that process state.
  adb shell "cmd deviceidle whitelist +$pkg >/dev/null; am set-inactive $pkg false; am set-standby-bucket $pkg active"
  lib="$(adb shell dumpsys package "$pkg" | tr -d '\r' | sed -n 's/^ *legacyNativeLibraryDir=//p' | head -n 1)/${abi/arm64-v8a/arm64}"
  echo "context: $(as_target 'id -Z' | tr -d '\r'), targetSdk $(adb shell dumpsys package "$pkg" | tr -d '\r' | sed -n 's/.*targetSdk=\([0-9]*\).*/\1/p' | head -n 1)"
fi

password=$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')
(
  umask 077
  cat >"$local_tmp/env" <<EOF
export RUNTIME_LIB_DIR=$lib RUNTIME_ASSETS=$base/runtime HOME=$base/home TMPDIR=$base/tmp
export XDG_CONFIG_HOME=$base/home/.config XDG_DATA_HOME=$base/home/.local/share
export XDG_STATE_HOME=$base/home/.local/state XDG_CACHE_HOME=$base/home/.cache
export SHELL=/system/bin/sh PATH=/system/bin OPENCODE_PASSWORD=$password
EOF
)
write_file "$local_tmp/env" "$base/env"
as_target "chmod 600 $base/env"
rm -f "$local_tmp/env"

mkfifo "$local_tmp/stdin"
start=$(date +%s%3N)
as_target "cd $base/ws && . $base/env && rm $base/env && exec /system/bin/sh $base/runtime/start.sh" \
  <"$local_tmp/stdin" >"$local_tmp/stdout" 2>"$local_tmp/stderr" &
adb_pid=$!
exec 3>"$local_tmp/stdin"

timeout 900 bash -c "until [[ -s '$local_tmp/stdout' ]] || ! kill -0 $adb_pid 2>/dev/null; do sleep 0.2; done" || true
ready=$(date +%s%3N)
first=$(head -n 1 "$local_tmp/stdout" || true)
url=$(jq -r '.url // empty' <<<"$first" 2>/dev/null || true)
if [[ ! $url =~ ^http://127\.0\.0\.1:[0-9]+$ ]]; then
  echo "service did not report a URL; stderr:" >&2
  tail -n 20 "$local_tmp/stderr" >&2
  exit 1
fi
echo "mode $mode: ready in $((ready - start))ms (first line: $first)"
grep -v '^runtime-proot: ' "$local_tmp/stderr" | tail -n 5 || true

port=${url##*:}
forward=$(adb forward tcp:0 "tcp:$port" | tr -d '\r')
status=0
SMOKE_URL="http://127.0.0.1:$forward" SMOKE_PASSWORD="$password" SMOKE_WORKSPACE="$base/ws" \
  "$RUNTIME_PROOT_DIR/smoke/api.sh" || status=$?

stop=$(date +%s%3N)
exec 3>&-
timeout 30 bash -c "while kill -0 $adb_pid 2>/dev/null; do sleep 0.2; done" && stopped=true || stopped=false
echo "stdin closed: service exited=$stopped in $(($(date +%s%3N) - stop))ms"
leftover=$(adb shell "ps -A -o PID,NAME | grep -E 'libproot|[ /]opencode\$' || true" | tr -d '\r')
echo "leftover processes: ${leftover:-none}"
as_target "du -sh $base/runtime/rootfs $base/runtime/rootfs-$abi.bin $base/home 2>/dev/null" | tr -d '\r'

if [[ ${SMOKE_KEEP:-0} != 1 && $status == 0 && -z $leftover ]]; then
  as_target "rm -rf $base"
  [[ $mode == app ]] && adb uninstall "$pkg" >/dev/null
fi
exit $status
