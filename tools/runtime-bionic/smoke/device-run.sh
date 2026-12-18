# Prepares the environment the companion gives the service and runs smoke.js with the payload's Bun.
# Runs on the device under whichever UID calls it:
#   /system/bin/sh device-run.sh <private base dir> <native lib dir> <runtime assets dir> <smoke.js>
set -eu

base="$1"
# The base is wiped below, so it must be a dedicated absolute directory, never / or a top-level one.
case "$base" in
  /*/*) ;;
  *) echo "refusing base directory '$base'" >&2; exit 1 ;;
esac
case "/$base/" in
  */../*) echo "refusing base directory '$base'" >&2; exit 1 ;;
esac
export RUNTIME_LIB_DIR="$2"
export RUNTIME_ASSETS="$3"
export HOME="$base/home"
export TMPDIR="$base/tmp"
export XDG_CONFIG_HOME="$HOME/.config"
export XDG_DATA_HOME="$HOME/.local/share"
export XDG_CACHE_HOME="$HOME/.cache"
export XDG_STATE_HOME="$HOME/.local/state"
export SHELL=/system/bin/sh
export PATH=/system/bin
workspace="$base/workspace"
rm -rf -- "${workspace:?}" "${TMPDIR:?}"
mkdir -p "$HOME" "$TMPDIR" "$workspace"

echo "identity: $(id)"
cd "$workspace"
status=0
"$RUNTIME_LIB_DIR/libbun.so" "$4" || status=$?
echo "private data: $(du -sh "$base" | cut -f1)"
exit "$status"
