# runtime-proot (experimental, #457)

Builds a pinned Linux userland payload that runs the upstream OpenCode V2 service on Android
without root: a Debian root file system started under PRoot from the app's
`nativeLibraryDir`. It is the Debian engine of the runtime companion (`android/runtime`), next
to the native Bun engine (`tools/runtime-bionic`); see [Android packaging](#android-packaging).
This directory produces and tests the payload. No binaries are committed: everything is
downloaded by checksum and built outside the repository.

Locations (see `lib.sh`): `RUNTIME_PROOT_ROOT` defaults to
`${TMPDIR:-/tmp}/opencode-runtime-proot`; `RUNTIME_PROOT_CACHE`, `RUNTIME_PROOT_WORK` and
`RUNTIME_PROOT_OUT` override its `cache/`, `work/` and `payload/` subdirectories. Each must be
an absolute path at least two levels deep. The scripts only delete inside the work directory,
and `stage.sh` only replaces an output directory that is empty or carries its
`.runtime-proot-payload` marker; it assembles the payload in a temporary sibling first.

## Components

All pins live in `sources.json`.

| Component | Pin | Origin | Trust |
|---|---|---|---|
| OpenCode | 2.5.1, same as the native engine, glibc build | built by `tools/runtime-bionic/build-bundle.sh` from the pinned source, without the proprietary Claude Agent SDK the upstream executable embeds | SHA-256 of the source archive |
| Root file system | Debian 13.8 trixie slim, epoch 1795392000 | official Debian image artifacts (debuerreotype), pinned commit per architecture | layer digest matches the OCI manifest at that commit |
| Extra packages | `ca-certificates git ripgrep procps less` | `snapshot.debian.org` at 20261123T000000Z | apt verifies the Debian archive signatures |
| PRoot | Termux fork 5.1.107.105 | `packages.termux.dev` | Termux `InRelease` signature → `Packages` → `.deb` SHA-256 |
| talloc, libandroid-shmem | 2.6.0, 0.7 | same | same |

The Termux binaries are bionic executables built for Android; the Debian userland is the
regular glibc distribution and runs unmodified inside the guest.

## Payload layout

```
$RUNTIME_PROOT_OUT/
  jniLibs/<abi>/libproot.so          PRoot (patched DT_NEEDED/soname/RUNPATH, 16 KB pages)
  jniLibs/<abi>/libproot-loader.so   PRoot loader (unmodified)
  jniLibs/<abi>/libtalloc.so
  jniLibs/<abi>/libandroid-shmem.so
  assets/runtime/start.sh            entry point
  assets/runtime/rootfs-<abi>.bin    guest root file system, gzip tarball (about 182 MB, 463 MB extracted)
  assets/runtime/rootfs-<abi>.sha256
  assets/runtime/packages-<abi>.txt  Debian package versions in the guest
  assets/runtime/manifest.json       versions, licenses, sources
  assets/runtime/licenses/           NOTICE.md and license texts
  SHA256SUMS
  .runtime-proot-payload             marker for stage.sh, not part of the APK
```

`rootfs-<abi>.bin` is byte for byte the `rootfs-<abi>.tar.gz` built in the work directory.
The Android build decompresses `*.gz` assets when packaging, so the staged name avoids that
extension; `start.sh` reads it with `tar -z` regardless of the name.

The APK must install the libraries as files (`extractNativeLibs="true"` /
`packaging.jniLibs.useLegacyPackaging = true`): PRoot executes `libproot-loader.so` by path.
Assets under `assets/runtime/` are copied to a private, writable directory (`RUNTIME_ASSETS`).
Assets are not split by ABI, so an APK per ABI should only carry its own `rootfs-<abi>.*`.

## Android packaging

The payload is split between two APKs signed with the same key:

- The runtime companion (`:runtime`, `-PdebianPayload=<payload>`) ships the PRoot libraries in
  its `jniLibs` for every ABI of the payload (about 0.4 MB each), because Android only executes
  files from an app's own `nativeLibraryDir`, and `start.sh`, `manifest.json` and `licenses/`
  under `assets/runtime-debian/`.
- The add-on (`:runtime-debian`, package `io.github.beppe2880.opencodemobile.runtime.debian`,
  `-PdebianPayload=<payload> -PdebianAbi=<abi>`) carries `rootfs-<abi>.bin` (stored
  uncompressed), `rootfs-<abi>.sha256`, `packages-<abi>.txt`, `manifest.json` and `licenses/` for
  one ABI under `assets/runtime/`. It has no code, no components and no permissions; build one
  APK per ABI. Without a payload it builds empty and the companion reports Debian as unavailable.

The companion finds the add-on through `<queries>`, reads it only when
`PackageManager.checkSignatures` reports the same key, and keeps the user's choice of engine
(Debian while the add-on is usable, native otherwise, until they choose) in its preferences. Its screen shows the choice, why Debian is unavailable
(add-on missing, signed with another key, or built for another CPU), the space used by the
Debian files, an action to remove them while Debian does not run, and the guest DNS warning.
Switching engine while the service runs restarts it with the other engine; the client sees a
new port and password, as after any restart.

The Debian engine's `RUNTIME_ASSETS` is `files/debian/` in the companion's private storage. On a
start whose `rootfs/.payload-sha256` does not match the add-on's `rootfs-<abi>.sha256` (first
start, or an add-on update with another archive), the companion streams the archive from the
add-on into that directory while computing its SHA-256, keeps it only when it matches and
writes the checksum file; `start.sh` then verifies and extracts it as described below. Once the
service runs, the copied archive is deleted, so the add-on archive is stored once on the device
besides the extracted 470 MB. Both engines share `HOME`, the workspace and the XDG config, data
and state directories, which is safe because they run the same OpenCode version; each keeps its
own `XDG_CACHE_HOME`, since downloaded packages may contain Bionic or glibc native code.

## Start contract

```
cwd = private workspace
RUNTIME_LIB_DIR=<nativeLibraryDir> RUNTIME_ASSETS=<private runtime dir> HOME=… TMPDIR=…
XDG_CONFIG_HOME=… XDG_DATA_HOME=… XDG_STATE_HOME=… XDG_CACHE_HOME=… [XDG_RUNTIME_DIR=…]
OPENCODE_PASSWORD=…
/system/bin/sh "$RUNTIME_ASSETS/start.sh"
```

All variables except `XDG_RUNTIME_DIR` are required. Paths must be absolute, without `:` or
spaces (they become PRoot bind specifications).

- stdout belongs to the service; its first line is `{"url":"http://127.0.0.1:<port>"}`.
  `start.sh` writes only short status lines to stderr and never prints the environment.
- The service is `opencode serve --stdio --hostname 127.0.0.1 --port 0` with HTTP Basic
  auth (user `opencode`, password `OPENCODE_PASSWORD`). It exits when stdin closes.
- First start (or a new `rootfs-<abi>.sha256`) verifies the archive SHA-256, rejects absolute
  or `..` entries, extracts with `tar --restrict` into `.rootfs.new`, makes it owner-writable,
  writes a stamp last and renames it to `rootfs/`. A lock directory prevents concurrent
  extraction; stale locks from dead processes are taken over. Later starts compare the stamp
  only.
- Environment: `start.sh` drops every inherited variable except `OPENCODE_PASSWORD`, then
  exports the guest environment (`HOME`, the XDG paths, Debian `PATH`, `SHELL=/bin/bash`,
  `TMPDIR=/tmp`, `LANG`, `TERM`, `OPENCODE_DISABLE_AUTOUPDATE=1`) and the variables PRoot needs
  (`LD_LIBRARY_PATH`, `PROOT_LOADER`, `PROOT_TMP_DIR`). A guest `/bin/sh` removes the PRoot
  variables before exec'ing OpenCode. The password is only inherited through the environment
  and never appears in any process command line.
- In the guest: same paths for `HOME`, the workspace and XDG directories (bound), `/tmp` is
  `$TMPDIR/guest-tmp`, the process appears as root
  (`--root-id`), hard links are emulated (`--link2symlink`). `/proc` entries hidden from
  apps (`loadavg`, `uptime`, `version`, `stat`, `vmstat`) are replaced with static values.
- **Resolver policy:** the guest resolves DNS with the servers in the root file system's
  `/etc/resolv.conf` (`1.1.1.1`, `8.8.8.8`), not with Android's network resolvers or its
  Private DNS setting. Queries leave the device unencrypted to those public resolvers, and
  networks that block outside DNS break name resolution in the guest. `start.sh` prints this
  warning to stderr on every start; a companion app should surface it to the user.

## Commands

Tools come from Nix; nothing is installed globally. All commands run from this directory.
`<serial>` is a dedicated emulator or test device.

```bash
# 1. Download and check pins (x86_64 ~300 MB incl. OpenCode; add arm64-v8a for both)
nix shell nixpkgs#jq -c ./fetch.sh x86_64
# 2. Optional: cross-check pins against signed upstream metadata
nix shell nixpkgs#jq nixpkgs#gnupg -c ./verify-upstream.sh x86_64 arm64-v8a
# 3. Build OpenCode (tools/runtime-bionic: fetch.sh, build-bundle.sh) and point here to its output
export RUNTIME_PROOT_OPENCODE=<RUNTIME_BIONIC_BUILD>/guest
#    Build the guest root file system (~1 min for x86_64, needs network for apt)
nix shell nixpkgs#jq nixpkgs#proot nixpkgs#gnutar -c ./build-rootfs.sh x86_64
# 4. Stage the payload into $RUNTIME_PROOT_OUT
nix shell nixpkgs#jq nixpkgs#patchelf nixpkgs#dpkg -c ./stage.sh x86_64
# 5. Smoke tests (uses adb forward, never reverse)
ANDROID_SERIAL=<serial> nix shell nixpkgs#jq nixpkgs#websocat -c ./smoke/device.sh shell
ANDROID_SERIAL=<serial> nix shell nixpkgs#jq nixpkgs#websocat -c ./smoke/device.sh app
```

`smoke/device.sh` modes:

- `shell`: runs from `/data/local/tmp` as the adb shell user (SELinux `shell`). Proves layout,
  extraction and startup, not app behavior.
- `app`: installs `smoke/probe`, a test-only code-less package (targetSdk 36, debuggable,
  `extractNativeLibs`), copies the assets into its private files directory and starts
  `start.sh` with `run-as`, so it runs as the app UID in the `runas_app` domain with the
  libraries in the real `nativeLibraryDir`. Because the probe has no components, the script
  adds it to the power-save allowlist; otherwise the background firewall chains drop even
  loopback connections to its UID. Differences from a real companion service: not forked from
  zygote (no app seccomp filter, no `untrusted_app` domain), no foreground-service state.

Both modes generate a random password per run (never printed), check the API without
prompting a model (`api.sh`: info, auth required, session create/delete, shell, file edit,
Git, ripgrep, file search, VCS status, PTY over WebSocket, event stream), close stdin and
verify that no process is left. `SMOKE_PUSH=0` reuses the installed payload (warm start),
`SMOKE_KEEP=1` keeps device files, `SMOKE_DEBUG=1` prints API responses.

## Results (x86_64 emulator, Android 16 / API 36, 2026-12-17)

Measured with the first version of `start.sh` (guest environment built with `env -i`, asset
named `rootfs-<abi>.tar.gz`). The environment allowlist without argv secrets was checked on a
Linux host with the host PRoot.

| | adb shell | probe app (run-as, targetSdk 36) |
|---|---|---|
| First start incl. checksum + extraction | 3.9 s | 3.9 s |
| Warm start to URL line | 0.41 s | 0.41 s |
| info, 401 without auth, session create/delete | pass | pass |
| shell (bash 5.2), `sed` edit, Git commit/status, ripgrep | pass | pass |
| file search, VCS status (after location reload) | pass | pass |
| PTY: create, type, read output over WebSocket | pass | pass |
| event stream | pass | pass |
| stop by closing stdin | 0.21 s, nothing left | 0.21 s, nothing left |

The revised `.bin` payload was also packaged in the companion (#460) and launched from its
foreground service, not `run-as`. On an Android 16 x86_64 emulator the archive inside the APK
matched the staged checksum. The service ran in `untrusted_app`, rejected an unauthenticated
request with 401, and accepted a connection from the client (#461) without port forwarding.
Creating a session, opening the interactive terminal, running `git init`, creating a file,
checking `git status` and running `rg --version` worked. Stop left no guest processes and the
next start bound a different port. No cloud account was used.

Storage: APK payload ~182 MB (rootfs archive) + 0.4 MB libraries; on device the extracted
root file system is 463 MB plus the copied archive (182 MB) unless the APK deletes or streams
it, and about 18 MB of service state in `HOME`.

With OpenCode 2.5.1 in the add-on (x86_64 emulator, API 36, 2026-12-18): the add-on APK is
195 MB (archive 193 MB), the companion grows by 0.4 MB per ABI. Switching a running native
service to Debian, including copying, verifying and extracting the archive, reached readiness in
about 7 s, and a first start from the stopped state in about 6 s; the copied archive was deleted
afterwards (463 MB left on disk), and switching back and stopping left no guest process.

Android versions (x86_64 emulators, 2026-12-23, `start.sh` as here): Android 10 (kernel 4.14), 12 and
14 start the service from a clean install, with `git clone` and `apt-get update` working. Android
8 (kernel 3.18) and 9 (4.4) extract the root file system but OpenCode exits there: the app sandbox
answers `ENOSYS` to calls such as `readlink`. The companion and the add-on therefore need Android 10.
Kernels before 4.8 use `PROOT_NO_SECCOMP`; no Android 10 phone with one was tested.

Signal handling (adb shell): `SIGTERM` to `opencode` exits everything in ~20 ms; `SIGTERM`
to `libproot.so` is ignored; `SIGKILL` to `libproot.so` takes ~11 s until the guest exits. A
supervisor should stop by closing stdin, then signal the guest service, then kill PRoot.

`build-rootfs.sh` produced bit-identical archives in two consecutive builds on the same host
(`ef16c974…`); other hosts and Nix tool versions are not yet compared.

## Limitations and open points

- Tested on one physical arm64 phone (HONOR, Android 16, 4 KB pages, 2026-12-22): first start in
  about 9 s, a prompt with tools, apt, Git over HTTPS and 10 minutes with the screen off. Other
  vendors and 16 KB page devices are untested.
- Android 12 and later kill child processes beyond 32 across all apps, the oldest first: that is
  the service itself. Large parallel builds can hit it.
- A new root file system replaces the old one: packages installed with apt are lost, `HOME` and the
  workspace stay.
- SELinux denies `setattr` on `/proc` paths to the app; these appear as audit messages and
  did not affect the checks.
- Plugin installation was not exercised.
- Termux keeps only the latest build of each package. When a pinned `.deb` rotates out,
  `fetch.sh` fails with a download error and `verify-upstream.sh` reports the current
  version: refresh the pins (version, path, SHA-256, source) in `sources.json` from the
  signed index. Building PRoot from source would remove this dependency.
- The service writes its own logs to `$XDG_DATA_HOME/opencode/log` in private storage.
- Commands run by the agent see `OPENCODE_PASSWORD` in their environment, as with any
  locally started server.
- First start needs ~650 MB free (archive + extraction).

## arm64-v8a plan

Same scripts with `arm64-v8a`. `build-rootfs.sh` runs the arm64 guest under
`qemu-aarch64` user mode through the host PRoot (`-q`) and takes several times longer. PRoot
starts QEMU with the guest root file system as its view, so a dynamically linked QEMU fails
to find its own libraries (for example `libatomic.so.1`); use the statically linked build.
The script checks this with a `/bin/true` probe before running apt.

```bash
nix shell nixpkgs#jq -c ./fetch.sh x86_64 arm64-v8a
nix shell nixpkgs#jq nixpkgs#proot nixpkgs#gnutar nixpkgs#pkgsStatic.qemu-user -c ./build-rootfs.sh arm64-v8a
nix shell nixpkgs#jq nixpkgs#patchelf nixpkgs#dpkg -c ./stage.sh x86_64 arm64-v8a
```

The Termux arm64 binaries already use 16 KB aligned segments; `stage.sh` keeps that when
patching.

## CI

`.github/workflows/runtime.yml` runs `fetch.sh`, `build-rootfs.sh` and `stage.sh` for each ABI
with the Nix commands above, pinned to the nixpkgs revision in the workflow (job `debian`).
`arm64-v8a` builds natively on an `ubuntu-24.04-arm` runner, so no QEMU is involved. The cache
directory is kept by `actions/cache`, keyed on the ABI and `sources.json`. Each ABI's payload
goes into its own add-on APK (`-PdebianAbi`) and into the runtime APK of that ABI
(`-PruntimeAbi`); the `runtime-beta` pre-release holds `OpenCode-Runtime-Debian-<version>-<abi>.apk`,
checksums in `SHA256SUMS-runtime`. A rotated Termux pin fails the `fetch.sh` step (see above).

## Licensing

PRoot is GPL-2.0-or-later, talloc LGPL-3.0-or-later, libandroid-shmem BSD-3-Clause, OpenCode
MIT, Debian packages per `/usr/share/doc/*/copyright` in the guest. `stage.sh` writes
`assets/runtime/licenses/NOTICE.md` with exact source URLs and checksums for the binaries;
Debian sources for the listed versions are on the pinned snapshot. Distributing the APK
requires offering these sources: `fetch-sources.py` collects them, with the native engine's Git, and
`runtime.yml` publishes them next to the APKs.
