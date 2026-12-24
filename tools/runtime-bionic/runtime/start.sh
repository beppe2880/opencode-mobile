# Starts the OpenCode service inside the Android companion. Invoked as
#   /system/bin/sh "$RUNTIME_ASSETS/start.sh"
# with the private workspace as working directory and RUNTIME_LIB_DIR (the app's native library
# directory), RUNTIME_ASSETS (this extracted directory), HOME, TMPDIR, XDG_CONFIG_HOME, XDG_DATA_HOME,
# XDG_CACHE_HOME, XDG_STATE_HOME, SHELL, PATH and OPENCODE_PASSWORD set.
# When the service listens, its first stdout line is {"url":"http://127.0.0.1:<port>"}; logs go to
# stderr. The service exits when its stdin closes, so the caller keeps stdin open while it runs.
set -eu

fail() {
  echo "opencode-runtime: $*" >&2
  exit 78
}

for name in RUNTIME_LIB_DIR RUNTIME_ASSETS HOME TMPDIR XDG_CONFIG_HOME XDG_DATA_HOME XDG_CACHE_HOME XDG_STATE_HOME; do
  eval "value=\${$name:-}"
  [ -n "$value" ] || fail "$name is not set"
done
[ -n "${OPENCODE_PASSWORD:-}" ] || fail "OPENCODE_PASSWORD is not set"
[ -x "$RUNTIME_LIB_DIR/libbun.so" ] || fail "libbun.so is missing from RUNTIME_LIB_DIR"
[ -f "$RUNTIME_ASSETS/opencode/index.js" ] || fail "opencode/index.js is missing from RUNTIME_ASSETS"

# Android only executes files from the native library directory. Tools reach them under their usual
# names through symlinks, which keep the executable's own location.
bin="$XDG_CACHE_HOME/opencode-runtime/bin"
mkdir -p "$bin" "$TMPDIR" "$XDG_CONFIG_HOME" "$XDG_DATA_HOME" "$XDG_STATE_HOME"
link() {
  if [ -f "$RUNTIME_LIB_DIR/$1" ]; then
    ln -sfn "$RUNTIME_LIB_DIR/$1" "$bin/$2"
  else
    rm -f "$bin/$2"
  fi
}
link libbun.so bun
link librg.so rg
link libopencode_pty.so opencode-pty
link libgit.so git
export PATH="$bin:${PATH:-/system/bin}"

[ -f "$RUNTIME_LIB_DIR/librg.so" ] && export OPENCODE_RIPGREP_PATH="$bin/rg"
[ -f "$RUNTIME_LIB_DIR/libopencode_pty.so" ] && export OPENCODE_PTY_BIN="$bin/opencode-pty"
[ -f "$RUNTIME_LIB_DIR/librust_pty.so" ] && export BUN_PTY_LIB="$RUNTIME_LIB_DIR/librust_pty.so"
[ -f "$RUNTIME_LIB_DIR/libparcel_watcher.so" ] && export OPENCODE_PARCEL_WATCHER_PATH="$RUNTIME_LIB_DIR/libparcel_watcher.so"
if [ -f "$RUNTIME_LIB_DIR/libgit.so" ]; then
  # Git runs its builtins through "git" on PATH and has no templates here. Its system config only
  # gives commits a default identity, which the user's own (global or per repository) overrides.
  export GIT_EXEC_PATH="$bin"
  export GIT_CONFIG_SYSTEM="$XDG_DATA_HOME/opencode-runtime/gitconfig"
  mkdir -p "$XDG_DATA_HOME/opencode-runtime"
  printf '[user]\n\tname = OpenCode\n\temail = opencode@localhost\n' >"$GIT_CONFIG_SYSTEM"
  export GIT_TEMPLATE_DIR="$XDG_DATA_HOME/opencode-runtime/git-templates"
  mkdir -p "$GIT_TEMPLATE_DIR"
fi
export OPENCODE_PTY_SOCKET_DIR="$TMPDIR"
export OPENCODE_DISABLE_AUTOUPDATE=1
export BUN_INSTALL="$XDG_DATA_HOME/bun"
export BUN_INSTALL_CACHE_DIR="$XDG_CACHE_HOME/bun/install"
export BUN_RUNTIME_TRANSPILER_CACHE_PATH="$XDG_CACHE_HOME/bun/transpiler"

# The empty bunfig and --no-env-file keep a workspace's bunfig.toml and .env out of the service.
exec "$RUNTIME_LIB_DIR/libbun.so" --smol --no-install --no-env-file --no-warnings \
  --config="$RUNTIME_ASSETS/bunfig.toml" \
  --user-agent="opencode/latest/2.5.1/cli" \
  "$RUNTIME_ASSETS/opencode/index.js" serve --stdio --hostname 127.0.0.1 --port 0
