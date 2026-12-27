"""Smoke-test the published APK on a blank CI emulator."""
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET

out = pathlib.Path("captures")
out.mkdir(exist_ok=True)
pkg = "com.omkar.latchgate"


def adb(*args):
    return subprocess.check_output(["adb", *args])


def capture(name):
    time.sleep(1.4)
    assert pkg in adb("shell", "dumpsys", "activity", "activities").decode()
    (out / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def tap(text):
    for _ in range(5):
        time.sleep(.8)
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        nodes = list(root.iter("node"))
        for node in reversed(nodes):
            if node.get("text") == text:
                x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
                adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
                return
    print([n.get("text") for n in nodes if n.get("text")])
    raise RuntimeError("Missing control " + text)


try:
    adb("install", str(next(pathlib.Path(".").glob("*.apk"))))
    adb("shell", "wm", "size", "1080x2400")
    adb("shell", "wm", "density", "420")
    adb("shell", "am", "start", "-W", "-n", pkg + "/.MainActivity")
    time.sleep(7)
    capture("intro")
    tap("Skip")
    tap("Continue to Today")
    capture("today")
    for page in ["Habits", "Insights", "Shields"]:
        tap(page)
        capture(page.lower())
    tap("Test")
    time.sleep(1)
    capture("sentence_gate")
    tap("Exit test")
except Exception:
    print(adb("logcat", "-b", "crash", "-d").decode()[-5000:])
    raise
