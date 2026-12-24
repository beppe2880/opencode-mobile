#!/usr/bin/env bash
# Runs the checks the current changes need, and only those. This is the check before a pull
# request: CI repeats it on main and on pull requests from other contributors.
#
#   tools/verify.sh              checks for what changed since origin/main, uncommitted files included
#   tools/verify.sh --all        every check, app packages included
#   tools/verify.sh --dry-run    prints what would run
#   VERIFY_BASE=<ref>            compares with another branch
#
# The app is packaged only when something about packaging changed: Kotlin code is already
# compiled by the tests, for Android and for iOS.
set -euo pipefail
cd "$(git -C "$(dirname "${BASH_SOURCE[0]}")" rev-parse --show-toplevel)"

all=0 dry=0
for arg in "$@"; do
  case "$arg" in
    --all) all=1 ;;
    --dry-run) dry=1 ;;
    *) sed -n '2,12s/^# \{0,1\}//p' "${BASH_SOURCE[0]}"; exit 2 ;;
  esac
done

base="$(git merge-base "${VERIFY_BASE:-origin/main}" HEAD)"
files="$({ git diff --name-only "$base"; git ls-files --others --exclude-standard; } | sort -u)"
changed() { ((all)) || grep -qE "$1" <<<"$files"; }

run() {
  local dir="$1"; shift
  echo "▶ ($dir) $*"
  ((dry)) || (cd "$dir" && "$@")
}

start=$SECONDS
gradle=()
code='^android/.*\.(kt|kts|java|js|html|css|sq|proto)$|^android/.*/(composeResources|res)/|^android/gradle|AndroidManifest\.xml$'
changed "$code" && gradle+=(spotlessCheck testDebugUnitTest)
# Kotlin/Native compiles the shared code on Linux; only linking the app needs a Mac.
changed '^android/.*/src/(commonMain|commonTest|iosMain|iosTest)/.*\.kt$|^android/.*\.gradle\.kts$|^android/gradle' &&
  gradle+=(compileKotlinIosArm64 compileKotlinIosSimulatorArm64 compileTestKotlinIosSimulatorArm64)
# Manifest, resources, dependencies and build setup: things only packaging and lint can break.
changed '^android/(app|runtime|runtime-debian)/|^android/.*\.gradle\.kts$|^android/gradle|AndroidManifest\.xml$|\.pro$' &&
  gradle+=(:app:lintDebug :app:assembleDebug)
# R8, as in a release.
changed '^android/app/build\.gradle\.kts$|^android/gradle/libs\.versions\.toml$|\.pro$|^android/app/src/main/java/.*/widget/' &&
  gradle+=(:app:assembleBenchmark)
changed '^android/benchmark/' && gradle+=(:benchmark:compileBenchmarkKotlin)

changed '^android/.*/values[^/]*/.*\.xml$|^iosApp/.*\.strings|^tools/(locales|ios-widget-strings)' &&
  run . bun test tools/locales.test.ts tools/ios-widget-strings.test.ts
changed '^tools/terminal|^android/feature/terminal/src/commonMain/composeResources/' &&
  run . bun test tools/terminal-touch.test.ts tools/terminal-selection.test.ts tools/terminal-fonts.test.ts
if changed '^api/|^tools/api-gen/|^android/core/api/'; then
  run tools/api-gen bun install --frozen-lockfile
  run tools/api-gen bun run check
fi
if changed '^tools/themes/|/theme/generated/'; then
  run tools/themes bun install --frozen-lockfile
  run tools/themes bun test
  run tools/themes bun run check
fi
((${#gradle[@]})) && run android ./gradlew "${gradle[@]}" --console=plain --quiet
if [[ " ${gradle[*]-} " == *" :app:assembleBenchmark "* ]]; then
  run . bash tools/check-r8-seeds.sh
fi
changed '^iosApp/' && echo "! iosApp changed: build it on a Mac too (android/AGENTS.md, iOS)"

((dry)) && exit 0
echo "✓ verified $(git rev-parse --short HEAD)$([[ -n "$(git status --porcelain)" ]] && echo ' with uncommitted changes') in $((SECONDS - start)) s"
