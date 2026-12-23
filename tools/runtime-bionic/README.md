# Experimental Android service payload

Prototype for issue #456: the OpenCode V2 service (`opencode serve`) running directly under an
Android app UID, with no root, no extra Linux userland and nothing installed system-wide. The
payload is built from pinned, hash-checked inputs for `x86_64` and `arm64-v8a`. Binaries never enter
git; the scripts only write to the directories below (see `common.sh`):

| Variable | Default | Contents |
|---|---|---|
| `RUNTIME_BIONIC_ROOT` | `${TMPDIR:-/tmp}/opencode-runtime-bionic` | parent of the three defaults below |
| `RUNTIME_BIONIC_CACHE` | `$RUNTIME_BIONIC_ROOT/cache` | verified downloads |
| `RUNTIME_BIONIC_BUILD` | `$RUNTIME_BIONIC_ROOT/build` | sources, toolchains, intermediate results, test APK |
| `RUNTIME_BIONIC_OUT` | `$RUNTIME_BIONIC_ROOT/payload` | the staged payload |
| `ANDROID_HOME` | `$ANDROID_SDK_ROOT`, then `$HOME/Android/Sdk` | build-tools 36.0.0, platform 36 |
| `ANDROID_NDK_HOME` | `$ANDROID_HOME/ndk/27.1.12297006` | NDK used by `build-natives.sh` |

All locations must be absolute paths at least two levels deep. Deletions are limited to
subdirectories of the build directory. `stage.sh` assembles the payload in a new temporary directory
next to the output and swaps it in only when the output is missing, empty or an earlier `stage.sh`
result (marked by `.runtime-bionic-payload`); any other existing output makes it stop untouched.

## Payload

```
payload/
  jniLibs/<abi>/libbun.so            Bun 1.4.5, official Android release build
  jniLibs/<abi>/libgit.so            Git 2.56.1, built for Bionic (local repositories only)
  jniLibs/<abi>/librg.so             ripgrep 16.0.0, built for Bionic
  jniLibs/<abi>/librust_pty.so       bun-pty 0.4.11 native terminal library
  jniLibs/arm64-v8a/libparcel_watcher.so   @parcel/watcher 2.5.1 Android addon (npm)
  assets/runtime/start.sh            launcher, run with /system/bin/sh
  assets/runtime/opencode/           OpenCode 2.5.1 service bundle (ABI independent JavaScript)
  assets/runtime/bunfig.toml         empty on purpose
  assets/runtime/licenses/           licenses of the bundled components
  assets/runtime/MANIFEST.sha256     hashes of every payload file
```

Android only executes files from the app's native library directory, so every executable ships as
`lib*.so`. `start.sh` links them under their usual names (`bun`, `git`, `rg`) in a private `bin`
directory at each start and puts it first on `PATH`.

## Companion contract (#458)

Packaging:

- Add `jniLibs/<abi>` to the APK's native libraries and keep them extracted on install:
  `packaging { jniLibs { useLegacyPackaging = true } }` (`android:extractNativeLibs="true"`).
  Libraries left inside the APK cannot be executed.
- Copy `assets/runtime/` into the APK assets as `runtime/`. On first start and after each update,
  extract it to a private directory, for example `filesDir/runtime`, replacing the previous copy.
- The app needs `android.permission.INTERNET`, also for loopback sockets.

Launch:

```
/system/bin/sh "$RUNTIME_ASSETS/start.sh"
```

- Working directory: the private workspace.
- Environment: `RUNTIME_LIB_DIR` (`ApplicationInfo.nativeLibraryDir`), `RUNTIME_ASSETS` (the
  extracted directory), `HOME`, `TMPDIR`, `XDG_CONFIG_HOME`, `XDG_DATA_HOME`, `XDG_CACHE_HOME`,
  `XDG_STATE_HOME`, `SHELL=/system/bin/sh`, `PATH` (at least `/system/bin`) and `OPENCODE_PASSWORD`.
  Missing values make `start.sh` exit with status 78 and a message on stderr.
- stdin must be a pipe the companion keeps open: the service exits cleanly as soon as stdin closes,
  which is the normal Stop. Destroy the process only if it outlives a timeout after that.
- The first stdout line is `{"url":"http://127.0.0.1:<port>"}` once the service listens on loopback;
  nothing else is printed before it. Logs go to stderr and to `$XDG_DATA_HOME/opencode/log/`.
- Authenticate with HTTP Basic, user `opencode`, password `OPENCODE_PASSWORD`. In this mode the
  service removes the password from its own environment, so tools and shells it starts do not
  inherit it. It remains readable in `/proc/<pid>/environ` by the same UID only.
- Optional: `OPENCODE_CONFIG_CONTENT` (JSON config) and the other `OPENCODE_*` variables pass through.

## Verified behavior

`smoke/` runs the payload exactly as above and checks the service over its loopback API, using a
scripted model on loopback so that no account or network is involved. Results on an x86_64
emulator (Android 16, API 36), as the throwaway test app (`untrusted_app`, targetSdk 36):

| Check | Result |
|---|---|
| First stdout line, startup | `{"url":"http://127.0.0.1:…"}` after 0.5–0.6 s |
| Requests without credentials | 401 |
| Session create and list, `/api/event` stream | pass |
| Prompt: streamed tool call, `write` tool edits a file, final answer | pass |
| File search (`/api/fs/find`, ripgrep) | pass |
| Git: `vcs init`, status, commit from the shell tool | pass |
| Shell tool command | pass |
| Interactive terminal (`/api/pty` + WebSocket) | pass |
| Stop by closing stdin | exit 0 within 0.2 s |
| Password in stdout, stderr or logs | absent |
| Memory after the run | RSS 270–450 MB, peak 280–500 MB |

The same checks pass as the `adb shell` user (`u:r:shell:s0`), which is not a substitute for the app
UID: the upstream static musl ripgrep worked there but was killed with `SIGSYS` by the app seccomp
filter, which is why every tool is now built for Bionic.

`arm64-v8a` was only exercised through the emulator's arm64 translation, which is not
representative: startup took 30–40 s, and Git started through `PATH` failed with "Unable to get
realpath of git", a translation error. It needs a run on a real arm64 device.

Not supported yet:

- Persistent terminals (`opencode-pty`): not built. The service logs a warning and runs shell
  commands directly; the regular terminal works.
- Git over HTTPS or SSH (built without curl, OpenSSL and an SSH client): local repositories only.
- File watching on `x86_64` (no Android addon on npm); on `arm64-v8a` the npm addon is 4 KB page
  aligned and fails to load on 16 KB page devices. Without the addon the service logs "watcher
  backend not supported" and keeps only per-file watches; recursive project watching is off.
- The terminal UI and web UI are not part of the payload.

## Footprint

| | x86_64 | arm64-v8a |
|---|---|---|
| Native libraries (uncompressed) | 123 MB (Bun 113 MB) | 117 MB (Bun 108 MB) |
| Runtime assets (uncompressed, shared) | 26 MB | 26 MB |
| Test APK with one ABI (deflate) | 60 MB | 60 MB |
| Private data after the smoke run | 1.8 MB | 1.4 MB |

## Provenance

All downloads are listed in `sources.lock` with their SHA-256; `fetch.sh` rejects any mismatch.

| Component | Source | Verification | License |
|---|---|---|---|
| OpenCode 2.5.1 | GitHub tag `v2.5.1` source archive | SHA-256 pin | MIT |
| npm dependencies of the bundle | `bun.lock` of that tag, `--frozen-lockfile` | lockfile integrity hashes | per package |
| Bun 1.4.5 (`linux-x64-android`, `linux-aarch64-android`, host `linux-x64`) | oven-sh/bun release | SHA-256 pin and `SHASUMS256.txt.asc` signed by `F3DC C08A 8572 C074 9B3E 1888 8EAB 4D40 A7B2 2B59` | MIT, statically links LGPL-2 JavaScriptCore (see `bun-LICENSE.md`) |
| ripgrep 16.0.0 | GitHub tag source archive, `--locked` | SHA-256 pin | MIT or Unlicense |
| Git 2.56.1 | kernel.org tarball | SHA-256 pin (matches kernel.org signed `sha256sums.asc`) | GPL-2.0 |
| bun-pty 0.4.11 | GitHub tag source archive, lockfile in the patch | SHA-256 pin | MIT |
| @parcel/watcher-android-arm64 2.5.1 | npm, via `bun.lock` | integrity hash | MIT |
| Toolchains | Android NDK 27.1.12297006, Rust 1.96.0 via rustup, Nix | pinned versions | - |

Patches in `patches/` are the only source changes:

- `opencode-2.5.1-android.patch`: adds `linux-{x64,arm64}-android` bundle targets (plain JavaScript
  instead of a compiled executable, no embedded tools, file watcher addon loaded from
  `OPENCODE_PARCEL_WATCHER_PATH`), uses inotify and turns off the fff file finder on Android.
  `relocate.ts` then makes the bundle independent of its install directory.
- `git-2.56.1-android.patch`: Bionic has no thread cancellation.
- `bun-pty-0.4.11-android.patch`: portable-pty 0.9, whose 0.8 release does not build for Android,
  with the resulting `Cargo.lock`.

The OpenCode patch also leaves out `@anthropic-ai/claude-agent-sdk`, which is proprietary, through the
stub upstream uses on workerd: the Claude Agent provider reports that it is not installed. With
`OPENCODE_CLAUDE_SDK_PATH` it is imported from that file instead. In the Debian engine the companion's
"Install from Anthropic" button (`ClaudeAgent.kt`) downloads the SDK and Claude Code from Anthropic's npm
packages, checksums pinned; its version must follow the one in OpenCode's `packages/core/package.json`.
`build-bundle.sh` builds the Debian engine's glibc executables (`$RUNTIME_BIONIC_BUILD/guest/`) from
the same patched sources.

The two Android bundle builds are byte-identical, so the JavaScript ships once. `third-party-notices.ts`
collects the licenses of the npm packages in `THIRD_PARTY_NOTICES.txt`.

## Rebuilding

Scratch use peaks at about 6 GB (node_modules with every platform's optional packages, 4.7 GB, can be
deleted after `build-bundle.sh`; the Rust toolchain takes 0.9 GB).

```sh
cd tools/runtime-bionic
./fetch.sh                 # download and verify the pinned inputs
./build-bundle.sh          # OpenCode bundle, about 2 minutes
./build-natives.sh         # git, rg, librust_pty for both ABIs, about 2 minutes plus the toolchain
./stage.sh                 # assemble $RUNTIME_BIONIC_OUT
```

To reuse existing directories, export the variables first, for example
`RUNTIME_BIONIC_CACHE=/path/to/cache RUNTIME_BIONIC_BUILD=/path/to/build RUNTIME_BIONIC_OUT=/path/to/new-payload ./stage.sh`.

## CI

`.github/workflows/runtime.yml` runs these four scripts on `ubuntu-24.04` (job `bun`), with Nix
pinned to the nixpkgs revision in the workflow (for `gnupg` and `rustup`), NDK 27.1.12297006 from
`sdkmanager` and the cache directory kept by `actions/cache`, keyed on `sources.lock`. It deletes
`node_modules` after `build-bundle.sh` and the Rust toolchain after `build-natives.sh` to stay
within the runner's disk. The payload then goes into one runtime APK per ABI
(`-PruntimeAbi=<abi>`). A manual run of the workflow (`gh workflow run runtime.yml --ref <branch>`)
produces the `runtime-release` artifact; with `publish` on `main` it replaces the `runtime-beta`
pre-release.

Smoke test under a real app UID on an emulator or a device (installs a throwaway debuggable app,
`io.github.beppe2880.opencodemobile.runtimesmoke`, signed with a key generated in the build directory):

```sh
nix shell nixpkgs#zip -c ./smoke/build-harness.sh x86_64      # or arm64-v8a
adb -s <device> install -r "$RUNTIME_BIONIC_BUILD/harness/runtime-smoke-x86_64.apk"   # path printed by the script
adb -s <device> shell am start -n io.github.beppe2880.opencodemobile.runtimesmoke/.SmokeActivity
adb -s <device> shell run-as io.github.beppe2880.opencodemobile.runtimesmoke cat files/smoke.done   # exit code when finished
adb -s <device> shell run-as io.github.beppe2880.opencodemobile.runtimesmoke cat files/smoke.out
adb -s <device> uninstall io.github.beppe2880.opencodemobile.runtimesmoke
```
