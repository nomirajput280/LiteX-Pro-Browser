#!/usr/bin/env bash
set -euo pipefail
trap 'status=$?; if ((status)); then timeout 12s adb logcat -b crash -d -t 100 || true; fi' EXIT
if [[ "$PHASE" == web-fixtures || "$PHASE" == downloads || "$PHASE" == noor ]]; then
  case "$PHASE" in
    web-fixtures) test_class=NexusWebSearchTest ;;
    downloads) test_class=NexusDownloadFlowTest ;;
    noor) test_class=NexusNoorShortcutTest ;;
  esac
  adb install mobile/Android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  target=${NEXUS_APP_PACKAGE:-com.rrrtech.nexusgx.browser.debug}
  entry=$(adb shell pm list instrumentation | grep -F "instrumentation:$target.test/" | awk '{print $1}' | cut -d: -f2 | tr -d '\r')
  [ -n "$entry" ]
  timeout 140s adb shell am instrument -w -e class "com.rrrtech.browser.$test_class" "$entry" | tee web-test.txt
  grep -E '^OK \([1-9][0-9]* tests?\)' web-test.txt
else
  NEXUS_SMOKE_PHASE="$PHASE" python3 -u mobile/tests/android_home_smoke.py
fi
