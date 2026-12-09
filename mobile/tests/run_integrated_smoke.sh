#!/usr/bin/env bash
set -euo pipefail
if [[ "$PHASE" == web-fixtures ]]; then
  adb install mobile/Android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  entry=$(adb shell pm list instrumentation | grep com.rrrtech.nexusgx.browser.debug.test | awk '{print $1}' | cut -d: -f2 | tr -d '\r')
  [ -n "$entry" ]
  adb shell am instrument -w "$entry" | tee web-test.txt
  grep -E '^OK \([1-9][0-9]* tests?\)' web-test.txt
else
  NEXUS_SMOKE_PHASE="$PHASE" python3 -u mobile/tests/android_home_smoke.py
fi
