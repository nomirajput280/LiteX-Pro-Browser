#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
mkdir -p "$ROOT/third_party"
cd "$ROOT/third_party"

if [ ! -d depot_tools ]; then
  git clone https://chromium.googlesource.com/chromium/tools/depot_tools.git
fi

export PATH="$PWD/depot_tools:$PATH"

if [ ! -d chromium/src ]; then
  mkdir -p chromium
  cd chromium
  fetch --no-history chromium
fi

echo "macOS Chromium checkout prepared at: $ROOT/third_party/chromium/src"
echo "Next: select a reviewed Chromium revision, run the platform build prerequisites, then gn gen/autoninja."
