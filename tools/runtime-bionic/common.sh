# shellcheck shell=bash disable=SC2034
# Shared locations and guarded deletion, sourced by the build scripts.
# RUNTIME_BIONIC_ROOT defaults to ${TMPDIR:-/tmp}/opencode-runtime-bionic; RUNTIME_BIONIC_CACHE,
# RUNTIME_BIONIC_BUILD and RUNTIME_BIONIC_OUT override its cache/, build/ and payload/ subdirectories.

root="${RUNTIME_BIONIC_ROOT:-${TMPDIR:-/tmp}/opencode-runtime-bionic}"
cache="${RUNTIME_BIONIC_CACHE:-$root/cache}"
build="${RUNTIME_BIONIC_BUILD:-$root/build}"
out="${RUNTIME_BIONIC_OUT:-$root/payload}"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"

for dir in "$cache" "$build" "$out"; do
  case "$dir" in
    /*/*) ;;
    *) echo "refusing unsafe location '$dir': use an absolute path at least two levels deep" >&2; exit 1 ;;
  esac
done

# Deletes a path only if it is strictly inside the build directory and not a symlink.
remove_owned() {
  local target
  for target in "$@"; do
    [[ -n "$target" ]] || { echo "refusing to delete an empty path" >&2; exit 1; }
    case "$target" in
      "$build"/?*) ;;
      *) echo "refusing to delete '$target' outside $build" >&2; exit 1 ;;
    esac
    [[ "/$target/" != */../* ]] || { echo "refusing to delete '$target' with .. in it" >&2; exit 1; }
    [[ -L "$target" ]] && { echo "refusing to delete symlink '$target'" >&2; exit 1; }
    rm -rf -- "$target"
  done
}
