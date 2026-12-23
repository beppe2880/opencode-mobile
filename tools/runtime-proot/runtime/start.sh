#!/system/bin/sh
# Starts the OpenCode V2 service inside the bundled Debian root file system under PRoot.
#
# Invoked as: /system/bin/sh "$RUNTIME_ASSETS/start.sh", cwd = private workspace.
# Required environment (absolute paths without ':' or spaces):
#   RUNTIME_LIB_DIR   nativeLibraryDir with libproot.so and libproot-loader.so
#   RUNTIME_ASSETS    writable runtime directory with rootfs-<abi>.bin (gzip tarball; the .bin
#                     name keeps APK packaging from decompressing it) and rootfs-<abi>.sha256
#   HOME TMPDIR XDG_CONFIG_HOME XDG_DATA_HOME XDG_STATE_HOME XDG_CACHE_HOME
#   OPENCODE_PASSWORD
# Optional: XDG_RUNTIME_DIR.
#
# The guest receives only an allowlisted environment: HOME and the XDG paths (bound at the
# same paths), OPENCODE_PASSWORD (inherited, never placed on a command line), Debian PATH and
# SHELL, TMPDIR=/tmp, LANG, TERM. Everything else from the caller is dropped.
#
# stdout belongs to the service: its first line is {"url":"http://127.0.0.1:<port>"}.
# This script only writes short status lines to stderr and never prints the environment.
# The service exits when stdin closes.
set -eu
umask 077

fail() {
  echo "runtime-proot: $*" >&2
  exit 1
}

check_path() {
  case "$2" in
    /*) ;;
    *) fail "$1 must be an absolute path" ;;
  esac
  # Paths become PRoot bind specs, which are ':' separated.
  case "$2" in
    *[:\ ]*) fail "$1 must not contain ':' or spaces" ;;
  esac
}

for name in RUNTIME_LIB_DIR RUNTIME_ASSETS HOME TMPDIR XDG_CONFIG_HOME XDG_DATA_HOME \
  XDG_STATE_HOME XDG_CACHE_HOME; do
  eval "value=\${$name:-}"
  [ -n "$value" ] || fail "$name is not set"
  check_path "$name" "$value"
done
[ -n "${OPENCODE_PASSWORD:-}" ] || fail "OPENCODE_PASSWORD is not set"
[ -z "${XDG_RUNTIME_DIR:-}" ] || check_path XDG_RUNTIME_DIR "$XDG_RUNTIME_DIR"
WORKSPACE=$(pwd -P)
check_path workspace "$WORKSPACE"

LIB_DIR=$RUNTIME_LIB_DIR
ASSETS=$RUNTIME_ASSETS
HOST_TMP=$TMPDIR
GUEST_HOME=$HOME
GUEST_XDG="XDG_CONFIG_HOME=$XDG_CONFIG_HOME XDG_DATA_HOME=$XDG_DATA_HOME XDG_STATE_HOME=$XDG_STATE_HOME XDG_CACHE_HOME=$XDG_CACHE_HOME"
[ -z "${XDG_RUNTIME_DIR:-}" ] || GUEST_XDG="$GUEST_XDG XDG_RUNTIME_DIR=$XDG_RUNTIME_DIR"

PROOT="$LIB_DIR/libproot.so"
[ -x "$PROOT" ] || fail "missing libproot.so"
[ -f "$LIB_DIR/libproot-loader.so" ] || fail "missing libproot-loader.so"

case "$(uname -m)" in
  x86_64) ABI=x86_64 ;;
  aarch64) ABI=arm64-v8a ;;
  *) fail "unsupported CPU $(uname -m)" ;;
esac
ROOTFS="$ASSETS/rootfs"
ARCHIVE="$ASSETS/rootfs-$ABI.bin"
CHECKSUM="$ASSETS/rootfs-$ABI.sha256"
STAMP="$ROOTFS/.payload-sha256"
LOCK="$ASSETS/.extract.lock"

acquire_lock() {
  if mkdir "$LOCK" 2>/dev/null; then
    echo $$ >"$LOCK/pid"
    return
  fi
  holder=$(cat "$LOCK/pid" 2>/dev/null || true)
  if [ -n "$holder" ] && kill -0 "$holder" 2>/dev/null; then
    fail "root file system extraction already running"
  fi
  rm -rf "$LOCK"
  mkdir "$LOCK" || fail "cannot lock the runtime directory"
  echo $$ >"$LOCK/pid"
}

# unpack -t | -x <directory>. Up to Android 10 tar has neither --restrict nor -o, its -z needs a gunzip
# that is not there, and gzip only reads its input. PRoot stands in for -o: apps cannot change owners.
unpack() {
  if tar --help 2>&1 | grep -q restrict; then
    case "$1" in
      -t) tar -tzf "$ARCHIVE" ;;
      -x) tar -xzof "$ARCHIVE" -C "$2" --restrict ;;
    esac
  else
    case "$1" in
      -t) gzip -d <"$ARCHIVE" | tar -tf - ;;
      -x)
        mkdir -p "$HOST_TMP/proot"
        gzip -d <"$ARCHIVE" | LD_LIBRARY_PATH="$LIB_DIR" PROOT_LOADER="$LIB_DIR/libproot-loader.so" \
          PROOT_TMP_DIR="$HOST_TMP/proot" "$PROOT" --root-id /system/bin/tar -xf - -C "$2"
        ;;
    esac
  fi
}

extract_rootfs() {
  want=$(cat "$CHECKSUM" 2>/dev/null || true)
  case "$want" in
    *[!0-9a-f]* | "") fail "invalid $(basename "$CHECKSUM")" ;;
  esac
  [ ${#want} -eq 64 ] || fail "invalid $(basename "$CHECKSUM")"
  if [ -f "$STAMP" ] && [ "$(cat "$STAMP")" = "$want" ]; then
    return
  fi

  acquire_lock
  trap 'rm -rf "$LOCK" "$ASSETS/.rootfs.new"' EXIT
  [ -f "$ARCHIVE" ] || fail "missing $(basename "$ARCHIVE")"
  echo "runtime-proot: verifying root file system" >&2
  got=$(sha256sum "$ARCHIVE" | cut -d ' ' -f 1)
  [ "$got" = "$want" ] || fail "root file system checksum mismatch"
  # Reject absolute names and parent references before writing anything. toybox tar -t
  # appends " -> target" to symlinks; relative targets stay inside the guest root.
  if unpack -t | sed 's/ -> .*//' | grep -Eq '^/|(^|/)\.\.(/|$)'; then
    fail "root file system archive contains unsafe paths"
  fi

  echo "runtime-proot: extracting root file system" >&2
  new="$ASSETS/.rootfs.new"
  rm -rf "$new"
  mkdir "$new"
  unpack -x "$new"
  # On old versions chmod -R fails on links whose target is not there.
  chmod -R u+rwX "$new" 2>/dev/null || find "$new" ! -type l -exec chmod u+rwX {} +
  echo "$want" >"$new/.payload-sha256"
  if [ -e "$ROOTFS" ]; then
    rm -rf "$ASSETS/.rootfs.old"
    mv "$ROOTFS" "$ASSETS/.rootfs.old"
  fi
  mv "$new" "$ROOTFS"
  rm -rf "$ASSETS/.rootfs.old" "$LOCK"
  trap - EXIT
}

extract_rootfs

# The guest resolver is fixed by the root file system, not by Android.
resolvers=$(sed -n 's/^nameserver[[:space:]]*//p' "$ROOTFS/etc/resolv.conf" 2>/dev/null | tr '\n' ' ')
echo "runtime-proot: warning: guest DNS queries go to ${resolvers:-no configured resolver}(rootfs /etc/resolv.conf), not to Android's Private DNS or network resolvers" >&2

GUEST_TMP="$HOST_TMP/guest-tmp"
FAKES="$ASSETS/proc-fakes"
mkdir -p "$GUEST_HOME" "$GUEST_TMP" "$HOST_TMP/proot" "$HOST_TMP/shm" "$FAKES"

set -- --kill-on-exit --link2symlink --sysvipc --root-id \
  --rootfs="$ROOTFS" \
  --bind=/dev --bind=/proc --bind=/sys \
  --bind=/proc/self/fd:/dev/fd \
  --bind="$HOST_TMP/shm:/dev/shm" \
  --bind="$GUEST_TMP:/tmp" \
  --bind="$GUEST_HOME" \
  --bind="$WORKSPACE" \
  --cwd="$WORKSPACE"

for entry in $GUEST_XDG; do
  dir=${entry#*=}
  mkdir -p "$dir"
  set -- "$@" --bind="$dir"
done

# Some /proc entries are hidden from apps; give the guest harmless static values instead.
fake_proc() {
  if ! cat "/proc/$1" >/dev/null 2>&1; then
    printf '%s\n' "$2" >"$FAKES/$1"
    PROC_BINDS="$PROC_BINDS --bind=$FAKES/$1:/proc/$1"
  fi
}
PROC_BINDS=""
fake_proc loadavg "0.00 0.00 0.00 1/1 1"
fake_proc uptime "1000.00 1000.00"
fake_proc version "Linux version 6.0.0-proot (runtime-proot) #1 SMP"
fake_proc stat "cpu  0 0 0 0 0 0 0 0 0 0"
fake_proc vmstat "nr_free_pages 0"
# shellcheck disable=SC2086
set -- "$@" $PROC_BINDS

# Drop every inherited variable except the password, then export the guest environment and
# the variables PRoot itself needs. The guest shell removes the PRoot ones before exec, so
# no value is ever passed through argv.
for name in $(env | sed -n 's/^\([A-Za-z_][A-Za-z0-9_]*\)=.*/\1/p'); do
  case "$name" in
    OPENCODE_PASSWORD) ;;
    *) unset "$name" 2>/dev/null || true ;;
  esac
done
export OPENCODE_PASSWORD
export HOME="$GUEST_HOME"
for entry in $GUEST_XDG; do
  export "${entry?}"
done
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
export SHELL=/bin/bash TMPDIR=/tmp LANG=C.UTF-8 TERM=xterm-256color
export OPENCODE_DISABLE_AUTOUPDATE=1
# Claude Agent, only when the user had the companion download it from Anthropic (ClaudeAgent.kt).
# PATH is the guest's by now. The link gives terminals the `claude` command, for `claude auth login`.
CLAUDE="$GUEST_HOME/.local/share/opencode-runtime/claude-agent"
if [ -x "$CLAUDE/claude" ] && [ -f "$CLAUDE/sdk.mjs" ]; then
  export OPENCODE_CLAUDE_SDK_PATH="$CLAUDE/sdk.mjs" OPENCODE_CLAUDE_PATH="$CLAUDE/claude" DISABLE_AUTOUPDATER=1
  /system/bin/ln -sfn "$CLAUDE/claude" "$ROOTFS/usr/local/bin/claude"
else
  /system/bin/rm -f "$ROOTFS/usr/local/bin/claude"
fi
export LD_LIBRARY_PATH="$LIB_DIR"
export PROOT_LOADER="$LIB_DIR/libproot-loader.so"
export PROOT_TMP_DIR="$HOST_TMP/proot"

# Kernels before 4.8 (Android 8 and many phones with 9) run seccomp and ptrace in an order this
# PRoot fails on: it then traces every system call, slower.
case "$(/system/bin/uname -r)" in
  3.* | 4.[0-7].*) export PROOT_NO_SECCOMP=1 ;;
esac

exec "$PROOT" "$@" /bin/sh -c \
  'unset LD_LIBRARY_PATH PROOT_LOADER PROOT_TMP_DIR PROOT_NO_SECCOMP; exec "$@"' sh \
  /opt/opencode/bin/opencode serve --stdio --hostname 127.0.0.1 --port 0
