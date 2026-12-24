#!/usr/bin/env python3
"""Pictures for the README, taken from the real app in an emulator. Usage: potret.py <apk> <demo-dir> <out-dir>
Opens only our own sample files (android/uji/demo), so no one else's content appears in the pictures."""
import functools, http.server, os, re, subprocess, sys, threading, time

APK, DEMO, OUT = sys.argv[1:4]
PKG = "com.musacmyk.artiin"
BERKAS = f"/data/data/{PKG}/cache/contoh"
os.makedirs(OUT, exist_ok=True)

def sh(*a, timeout=400): return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=timeout, errors="replace").stdout
def shell(c): return sh("shell", c)
def shot(n):
    with open(f"{OUT}/{n}.png", "wb") as f: subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f)
    print("potret", n, flush=True)
def nodes():
    """(text or description, x1, y1, x2, y2) of everything on screen."""
    shell("rm -f /sdcard/u.xml; uiautomator dump --windows /sdcard/u.xml || uiautomator dump /sdcard/u.xml")
    out = []
    for tag in re.findall(r"<node [^>]*>", sh("exec-out", "cat", "/sdcard/u.xml")):
        b = re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"', tag)
        for k in ("text", "content-desc"):
            m = re.search(rf'\b{k}="([^"]+)"', tag)
            if m and b: out.append((m[1], *map(int, b.groups())))
    return out
def find(t): return next((n for n in nodes() if re.fullmatch(t, n[0])), None)
def wait(t, sec=60):
    end = time.time() + sec
    while time.time() < end:
        n = find(t)
        if n: return n
        time.sleep(1)
    shot("gagal"); print([n[0] for n in nodes()]); sys.exit(f"tidak ditemukan: {t}")
def tap(t, sec=60):
    n = wait(t, sec); shell(f"input tap {(n[1] + n[3]) // 2} {(n[2] + n[4]) // 2}"); time.sleep(1.5)
def swipe(a, b): shell(f"input swipe 540 {a} 540 {b} 900"); time.sleep(1.5)
def clean_bar():
    shell("settings put global sysui_demo_allowed 1")
    for c in ("enter", "clock -e hhmm 0900", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e fully true",
              "network -e mobile hide", "notifications -e visible false"): shell(f"am broadcast -a com.android.systemui.demo -e command {c}")
def buka(berkas, mime):
    shell(f"am start -n {PKG}/.MainActivity -a android.intent.action.VIEW -d file://{BERKAS}/{berkas} -t {mime}"); time.sleep(4)
def unduh_bahasa(nama):
    """Taps the download button on that language's row."""
    y = wait(nama, 20)[2]
    b = min((n for n in nodes() if n[0] == "Unduh"), key=lambda n: abs(n[2] - y))
    shell(f"input tap {(b[1] + b[3]) // 2} {(b[2] + b[4]) // 2}"); time.sleep(1)

sh("root"); time.sleep(5); sh("wait-for-device")
shell("settings put global hide_error_dialogs 1"); time.sleep(25)
print(sh("install", APK))
for izin in ("SYSTEM_ALERT_WINDOW", "PROJECT_MEDIA"): shell(f"appops set {PKG} {izin} allow")
shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS"); clean_bar()
shell(f"am start -n {PKG}/.MainActivity"); time.sleep(12)
# Straight into the app's own folder, owned by the app, so no file picker is needed
shell(f"mkdir -p {BERKAS}")
for f in ("The-Old-Lighthouse.docx", "komik-hujan.png"): print(sh("push", f"{DEMO}/{f}", f"{BERKAS}/{f}"))
shell(f"chown -R $(stat -c %u:%g /data/data/{PKG}) {BERKAS}; restorecon -RF {BERKAS}")

# 1. Languages
tap("Bahasa")
for i, b in enumerate(("Indonesia", "Inggris", "Jepang"), 1): unduh_bahasa(b); wait(f"{i} bahasa terpasang", 240); time.sleep(1)
shot("bahasa")

# 2-3. A Word document
buka("The-Old-Lighthouse.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
wait("Terjemahkan ke Indonesia"); shot("dokumen-1-pilih")
tap("Terjemahkan ke Indonesia"); wait("Tersimpan", 120); time.sleep(1); shot("dokumen-2-selesai")
swipe(1700, 700); shot("dokumen-3-pratinjau")

# 4. A comic page
buka("komik-hujan.png", "image/png")
tap("Terjemahkan ke Indonesia"); wait("Tersimpan", 180); time.sleep(3); shot("komik-1-selesai")
swipe(1900, 500); time.sleep(3); shot("komik-2-pratinjau")
swipe(1900, 900); time.sleep(2); shot("komik-3-pratinjau")
hasil = shell("find /sdcard/Download/Artiin -name '*.jpg'").strip().splitlines()
print(shell("find /sdcard/Download/Artiin -type f"))
if hasil: sh("pull", hasil[0], f"{OUT}/komik-hasil.jpg")

# Dark theme
shell("cmd uimode night yes"); time.sleep(4); clean_bar(); shot("gelap-komik")
tap("Dokumen"); time.sleep(1); shot("gelap-dokumen"); swipe(1700, 700); shot("gelap-pratinjau")
shell("cmd uimode night no"); time.sleep(4); clean_bar()

# Terjemah layar over our own article, shown by the phone's browser
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a): pass
threading.Thread(target=http.server.ThreadingHTTPServer(("127.0.0.1", 8000), functools.partial(Q, directory=DEMO)).serve_forever, daemon=True).start()
sh("reverse", "tcp:8000", "tcp:8000")
tap("Komik"); swipe(600, 1900); swipe(600, 1900); tap("Tutup", 20)
for _ in range(4):
    if find("Aktifkan tombol mengambang"): break
    swipe(1700, 900)
shot("layar-1-panel"); tap("Aktifkan tombol mengambang"); wait("Terjemahkan layar", 30)
shell("echo '_ --disable-fre --no-default-browser-check --no-first-run' > /data/local/tmp/chrome-command-line; chmod 644 /data/local/tmp/chrome-command-line; am set-debug-app --persistent com.android.chrome")
shell("am start -a android.intent.action.VIEW -d http://127.0.0.1:8000/artikel.html"); time.sleep(15); clean_bar(); shot("layar-2-asli")
tap("Terjemahkan layar"); time.sleep(8); shot("layar-3-terjemahan")
