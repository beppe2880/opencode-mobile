#!/usr/bin/env bash
# Cross-compiles the payload's native tools against Bionic with the Android NDK:
#   git (local repositories, no HTTPS transport), ripgrep and bun-pty's librust_pty.
#   build-natives.sh [git|rg|pty ...]   (default: all, for x86_64 and arm64-v8a)
# Android app processes run under a seccomp filter that kills the upstream static musl ripgrep with
# SIGSYS, so every executable is built for Bionic. Run fetch.sh first. Results go to
# $RUNTIME_BIONIC_BUILD/natives/<abi>/ and stage.sh picks them up.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=common.sh
source "$here/common.sh"
ndk="${ANDROID_NDK_HOME:-$sdk/ndk/27.1.12297006}"
api=29
rust_version=1.96.0
components=("$@")
[[ $# -gt 0 ]] || components=(git rg pty)

grep -q '^Pkg.Revision = 27.1.12297006$' "$ndk/source.properties" || { echo "NDK 27.1.12297006 not found at $ndk" >&2; exit 1; }
llvm="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
abis=("x86_64:x86_64-linux-android" "arm64-v8a:aarch64-linux-android")
want() { [[ " ${components[*]} " == *" $1 "* ]]; }

build_git() {
  local abi="$1" triple="$2" src="$build/git-$1"
  remove_owned "$src"
  mkdir -p "$src"
  tar xJf "$cache/git-2.56.1.tar.xz" -C "$src" --strip-components=1
  patch -d "$src" -p1 --quiet <"$here/patches/git-2.56.1-android.patch"
  make -C "$src" -j"$(nproc)" git \
    CC="$llvm/$triple$api-clang" AR="$llvm/llvm-ar" \
    CFLAGS="-O2 -g0" LDFLAGS="-Wl,-z,max-page-size=16384" \
    uname_S=Linux uname_O=Android uname_M="${triple%%-*}" uname_R=android uname_P=unknown uname_V=unknown \
    prefix=/opencode-runtime SHELL_PATH_CQ_SQ='"/system/bin/sh"' \
    NO_CURL=1 NO_OPENSSL=1 NO_EXPAT=1 NO_GETTEXT=1 NO_ICONV=1 NO_TCLTK=1 NO_PERL=1 NO_PYTHON=1 NO_RUST=1 \
    NO_REGEX=NeedsStartEnd CSPRNG_METHOD=arc4random PTHREAD_LIBS= NEEDS_LIBRT= NO_INSTALL_HARDLINKS=1 >/dev/null
  install -D -m 755 "$src/git" "$build/natives/$abi/libgit.so"
  "$llvm/llvm-strip" "$build/natives/$abi/libgit.so"
  install -D -m 644 "$src/COPYING" "$build/natives/licenses/git-COPYING"
  remove_owned "$src"
}

rust_env() {
  export RUSTUP_HOME="$build/rust/rustup" CARGO_HOME="$build/rust/cargo"
  local toolchain="$RUSTUP_HOME/toolchains/$rust_version-x86_64-unknown-linux-gnu"
  if [[ ! -x "$toolchain/bin/cargo" ]]; then
    nix shell nixpkgs#rustup -c rustup toolchain install "$rust_version" --profile minimal \
      --target x86_64-linux-android,aarch64-linux-android >/dev/null
  fi
  export PATH="$toolchain/bin:$PATH"
  [[ "$(rustc --version)" == "rustc $rust_version "* ]]
  export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$llvm/x86_64-linux-android$api-clang"
  export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$llvm/aarch64-linux-android$api-clang"
  export CARGO_TARGET_X86_64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
  export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
}

build_rg() {
  local src="$build/ripgrep-16.0.0"
  remove_owned "$src"
  mkdir -p "$src"
  tar xzf "$cache/ripgrep-16.0.0-src.tar.gz" -C "$src" --strip-components=1
  for pair in "${abis[@]}"; do
    IFS=: read -r abi triple <<<"$pair"
    (cd "$src" && cargo build --quiet --release --locked --target "$triple")
    install -D -m 755 "$src/target/$triple/release/rg" "$build/natives/$abi/librg.so"
    "$llvm/llvm-strip" "$build/natives/$abi/librg.so"
  done
  install -D -m 644 "$src/LICENSE-MIT" "$build/natives/licenses/ripgrep-LICENSE-MIT"
  install -D -m 644 "$src/UNLICENSE" "$build/natives/licenses/ripgrep-UNLICENSE"
  remove_owned "$src"
}

build_pty() {
  local src="$build/bun-pty-0.4.11"
  remove_owned "$src"
  mkdir -p "$src"
  tar xzf "$cache/bun-pty-0.4.11-src.tar.gz" -C "$src" --strip-components=1
  patch -d "$src" -p1 --quiet <"$here/patches/bun-pty-0.4.11-android.patch"
  for pair in "${abis[@]}"; do
    IFS=: read -r abi triple <<<"$pair"
    (cd "$src/rust-pty" && cargo build --quiet --release --locked --target "$triple")
    install -D -m 755 "$src/rust-pty/target/$triple/release/librust_pty.so" "$build/natives/$abi/librust_pty.so"
  done
  install -D -m 644 "$src/LICENSE" "$build/natives/licenses/bun-pty-LICENSE"
  remove_owned "$src"
}

if want git; then
  for pair in "${abis[@]}"; do
    IFS=: read -r abi triple <<<"$pair"
    build_git "$abi" "$triple"
  done
fi
if want rg || want pty; then rust_env; fi
if want rg; then build_rg; fi
if want pty; then build_pty; fi
ls -la "$build/natives/"* >&2
