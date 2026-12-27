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


def nodes_now():
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        nodes = list(root.iter("node"))
        wait = next((n for n in nodes if n.get("text") == "Wait" and n.get("package") == "android"), None)
        if wait is None:
            return nodes
        x,y,r,b = map(int, re.findall(r"\d+", wait.get("bounds")))
        adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
        time.sleep(3)
    raise RuntimeError("Emulator is unresponsive")


def capture(name):
    time.sleep(1.4)
    assert any(n.get("package") == pkg for n in nodes_now())
    assert pkg in adb("shell", "dumpsys", "activity", "activities").decode()
    (out / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def tap(text):
    for _ in range(5):
        time.sleep(.8)
        nodes = nodes_now()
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
    time.sleep(15)
    nodes_now()
    adb("shell", "am", "start", "-W", "-n", pkg + "/.MainActivity")
    time.sleep(7)
    capture("intro")
    tap("Skip")
    tap("Continue to Today")
    capture("today")
    for page in ["Habits", "Insights", "Shields"]:
        tap(page)
        capture(page.lower())
    for _ in range(5):
        field = next((n for n in nodes_now() if n.get("class") == "android.widget.EditText" and n.get("package") == pkg), None)
        if field is not None:
            break
        adb("shell", "input", "swipe", "760", "1660", "760", "1160", "650")
        time.sleep(1)
    if field is None:
        capture("missing_search")
        raise RuntimeError("App search field not found")
    x,y,r,b = map(int, re.findall(r"\d+", field.get("bounds")))
    adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
    time.sleep(1)
    adb("shell", "input", "text", "clok")
    capture("search")
    assert any(n.get("text") == "Clock" for n in nodes_now()), "Expected Clock for clok"
    tap("Clear")
    tap("Done")
    adb("shell", "input", "swipe", "720", "650", "720", "1850", "300")
    tap("Test")
    time.sleep(1)
    capture("sentence_gate")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
except Exception:
    print(adb("logcat", "-b", "crash", "-d").decode()[-5000:])
    raise
