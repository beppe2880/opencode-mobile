#!/usr/bin/env bash
# Downloads the pinned inputs listed in sources.lock and verifies their SHA-256 hashes and the
# signature of Bun's release checksums. Nothing is installed; files land in the cache directory
# (RUNTIME_BIONIC_CACHE, see common.sh).
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=common.sh
source "$here/common.sh"
# Robobun <robobun@oven.sh>, the key that signs Bun's release SHASUMS256.txt.
bun_key=F3DCC08A8572C0749B3E18888EAB4D40A7B22B59

mkdir -p "$cache"
while IFS=$'\t' read -r name url sha; do
  [[ -z "$name" || "$name" == \#* ]] && continue
  file="$cache/$name"
  if [[ ! -f "$file" ]] || ! echo "$sha  $file" | sha256sum -c --status; then
    echo "fetch $name" >&2
    curl -sSfL --retry 3 -o "$file.part" "$url"
    mv "$file.part" "$file"
  fi
  echo "$sha  $file" | sha256sum -c --quiet || { echo "hash mismatch: $name" >&2; exit 1; }
done < "$here/sources.lock"

# The release zips are pinned above; the signature proves those pins match what Bun's release key signed.
gnupg="$cache/gnupg"
mkdir -p "$gnupg"
chmod 700 "$gnupg"
[[ -f "$cache/bun-signing-key.asc" ]] ||
  curl -sSfL -o "$cache/bun-signing-key.asc" "https://keys.openpgp.org/vks/v1/by-fingerprint/$bun_key"
# shellcheck disable=SC2016
nix shell nixpkgs#gnupg -c bash -euo pipefail -c '
  export GNUPGHOME="$1"
  gpg --batch --quiet --import "$2/bun-signing-key.asc" 2>/dev/null
  status="$(gpg --batch --status-fd 1 --verify "$2/bun-SHASUMS256.txt.asc" 2>/dev/null)"
  grep -q "^\[GNUPG:\] VALIDSIG $3 " <<<"$status" || { echo "Bun checksum signature is not from $3" >&2; exit 1; }
  gpg --batch --decrypt "$2/bun-SHASUMS256.txt.asc" 2>/dev/null >"$2/bun-SHASUMS256.txt"
' _ "$gnupg" "$cache" "$bun_key"
for zip in bun-linux-x64.zip bun-linux-x64-android.zip bun-linux-aarch64-android.zip; do
  grep -q "^$(sha256sum "$cache/$zip" | cut -d' ' -f1)  $zip\$" "$cache/bun-SHASUMS256.txt" ||
    { echo "$zip is not in Bun's signed checksums" >&2; exit 1; }
done
echo "inputs verified in $cache" >&2
