#!/bin/bash
# Runs the emulator tests and keeps their screenshots, also when a test fails.
./gradlew :app:connectedDebugAndroidTest
hasil=$?
mkdir -p ../hasil-uji
adb pull /sdcard/Download/uji ../hasil-uji || true
adb logcat -d -s AndroidRuntime:E TestRunner:* System.out:I > ../hasil-uji/log.txt || true
grep -E "UJI|failed|AssertionError|FATAL" ../hasil-uji/log.txt | head -60
# SEMENTARA: pratinjau kecil di log
pip install -q --break-system-packages pillow >/dev/null 2>&1
python3 - <<'PY'
import glob,io,base64,os
from PIL import Image
for f in sorted(glob.glob('../hasil-uji/uji/*.png')):
    im=Image.open(f).convert('RGB'); im.thumbnail((420,840)); b=io.BytesIO(); im.save(b,'JPEG',quality=70)
    d=base64.b64encode(b.getvalue()).decode()
    for i in range(0,len(d),3000): print('IMG|%s|%s'%(os.path.basename(f),d[i:i+3000]))
PY
exit $hasil
