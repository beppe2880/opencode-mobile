# shellcheck shell=bash disable=SC2034
# Shared helpers for the PRoot runtime scripts. Source, do not execute.
# Locations: RUNTIME_PROOT_ROOT defaults to ${TMPDIR:-/tmp}/opencode-runtime-proot;
# RUNTIME_PROOT_CACHE, RUNTIME_PROOT_WORK and RUNTIME_PROOT_OUT override its cache/, work/ and
# payload/ subdirectories.

RUNTIME_PROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
SOURCES="$RUNTIME_PROOT_DIR/sources.json"
ROOT_DIR=${RUNTIME_PROOT_ROOT:-${TMPDIR:-/tmp}/opencode-runtime-proot}
CACHE_DIR=${RUNTIME_PROOT_CACHE:-$ROOT_DIR/cache}
WORK_DIR=${RUNTIME_PROOT_WORK:-$ROOT_DIR/work}
PAYLOAD_DIR=${RUNTIME_PROOT_OUT:-$ROOT_DIR/payload}
# <abi>/opencode and THIRD_PARTY_NOTICES.txt, built by tools/runtime-bionic/build-bundle.sh.
OPENCODE_DIR=${RUNTIME_PROOT_OPENCODE:-$ROOT_DIR/opencode}
PAYLOAD_MARKER=".runtime-proot-payload"

die() {
  echo "error: $*" >&2
  exit 1
}

for dir in "$CACHE_DIR" "$WORK_DIR" "$PAYLOAD_DIR"; do
  case "$dir" in
    /*/*) ;;
    *) die "refusing unsafe location '$dir': use an absolute path at least two levels deep" ;;
  esac
  [[ "/$dir/" != */../* ]] || die "refusing location '$dir' with .. in it"
done

require() {
  local tool
  for tool in "$@"; do
    command -v "$tool" >/dev/null 2>&1 || die "missing '$tool'; run inside the nix shell from README.md"
  done
}

check_abi() {
  case "$1" in
    x86_64 | arm64-v8a) ;;
    *) die "unsupported ABI '$1' (expected x86_64 or arm64-v8a)" ;;
  esac
}

pin() {
  jq -er "$1" "$SOURCES"
}

# Deletes paths only when they are strictly inside $WORK_DIR and not symlinks.
remove_owned() {
  local target
  for target in "$@"; do
    [[ -n $target ]] || die "refusing to delete an empty path"
    case "$target" in
      "$WORK_DIR"/?*) ;;
      *) die "refusing to delete '$target' outside $WORK_DIR" ;;
    esac
    [[ "/$target/" != */../* ]] || die "refusing to delete '$target' with .. in it"
    [[ ! -L $target ]] || die "refusing to delete symlink '$target'"
    rm -rf -- "$target"
  done
}

# Downloads $1 to $2 unless a file with the expected SHA-256 ($3) is already there.
fetch_pinned() {
  local url=$1 out=$2 sha=$3
  if [[ -f $out ]] && echo "$sha  $out" | sha256sum -c --status; then
    return
  fi
  mkdir -p "$(dirname "$out")"
  curl -fsSL --retry 3 -o "$out.part" "$url" || die "download failed: $url"
  if ! echo "$sha  $out.part" | sha256sum -c --status; then
    rm -f -- "$out.part"
    die "checksum mismatch for $url"
  fi
  mv -- "$out.part" "$out"
}
