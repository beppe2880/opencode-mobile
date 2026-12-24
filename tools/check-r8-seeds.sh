#!/usr/bin/env bash
# Fails when R8 removed a constructor that libraries call by reflection: without them the widget
# loads forever in release (#106). Run after `:app:assembleBenchmark`, the release code signed with
# the debug key.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../android"
for flavor in github play; do
  seeds="app/build/outputs/mapping/${flavor}Benchmark/seeds.txt"
  for constructor in \
    'androidx.work.OverwritingInputMerger: OverwritingInputMerger()' \
    'io.github.beppe2880.opencodemobile.widget.RefreshWidgetAction: RefreshWidgetAction()'; do
    if ! grep -qxF "$constructor" "$seeds"; then
      echo "::error::R8 removed $constructor from $seeds; check android/app/proguard-rules.pro."
      exit 1
    fi
  done
done
