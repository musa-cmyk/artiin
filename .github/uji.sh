#!/bin/bash
# Runs the emulator tests and keeps their screenshots, also when a test fails.
./gradlew :app:connectedDebugAndroidTest
hasil=$?
mkdir -p ../hasil-uji
adb pull /sdcard/Download/uji ../hasil-uji || true
adb logcat -d -s AndroidRuntime:E TestRunner:* System.out:I > ../hasil-uji/log.txt || true
grep -E "UJI|failed|AssertionError|FATAL" ../hasil-uji/log.txt | cut -c1-900 | head -120
exit $hasil
