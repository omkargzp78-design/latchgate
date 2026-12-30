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


def check_text(text):
    time.sleep(1)
    assert any(n.get("text") == text for n in nodes_now()), text


def edit_name():
    time.sleep(1)
    node = next(n for n in nodes_now() if n.get("class") == "android.widget.EditText" and n.get("package") == pkg)
    x,y,r,b = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
    time.sleep(1)
    adb("shell", "input", "text", "Reading")
    time.sleep(1)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


def reveal(text):
    for _ in range(14):
        time.sleep(.7)
        if any(n.get("text")==text for n in nodes_now()):
            return
        adb("shell", "input", "swipe", "700", "1600", "700", "800", "450")
    raise RuntimeError("Could not scroll to " + text)


def scroll_top():
    for _ in range(4):
        adb("shell", "input", "swipe", "700", "650", "700", "1900", "300")
        time.sleep(0.35)


def switch_on(text):
    for attempt in range(3):
        reveal(text)
        nodes = nodes_now()
        label = next(n for n in nodes if n.get("text") == text)
        x, y, r, b = map(int, re.findall(r"\d+", label.get("bounds")))
        mid = (y + b) // 2
        if mid > 2100 or mid < 200:
            adb("shell", "input", "swipe", "700", "1600", "700", "1100", "400")
            time.sleep(0.5)
            continue
        for node in nodes:
            if node.get("checkable") != "true":
                continue
            l, t, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
            if t <= mid <= bottom:
                if node.get("checked") == "true":
                    return
                adb("shell", "input", "tap", str((l + right) // 2), str((t + bottom) // 2))
                time.sleep(1.0)
                after = nodes_now()
                lbl2 = next((n for n in after if n.get("text") == text), None)
                if lbl2 is not None:
                    _, y2, _, b2 = map(int, re.findall(r"\d+", lbl2.get("bounds")))
                    m2 = (y2 + b2) // 2
                    for n2 in after:
                        if n2.get("checkable") == "true":
                            _, t2, _, bt2 = map(int, re.findall(r"\d+", n2.get("bounds")))
                            if t2 <= m2 <= bt2 and n2.get("checked") == "true":
                                return
                break
    print("SWITCH DEBUG failed to turn on:", text)
    raise RuntimeError("Could not toggle on " + text)


try:
    assert adb("shell","getprop","ro.kernel.qemu").strip()==b"1", "CI emulator only"
    adb("install", str(next(pathlib.Path(".").glob("*.apk"))))
    adb("shell","appops","set",pkg,"GET_USAGE_STATS","allow")
    adb("shell","appops","set",pkg,"SYSTEM_ALERT_WINDOW","allow")
    adb("shell","pm","grant",pkg,"android.permission.POST_NOTIFICATIONS")
    adb("shell", "wm", "size", "1080x2400")
    adb("shell", "wm", "density", "420")
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
    time.sleep(15)
    nodes_now()
    adb("shell", "am", "start", "-W", "-n", pkg + "/.MainActivity")
    time.sleep(7)
    capture("intro")
    tap("Skip")
    tap("Continue to Today")
    tap("Habits")
    check_text("Reward groups")
    tap("＋ Group")
    capture("group_editor")
    tap("Cancel")
    tap("＋ Habit")
    tap("Manual")
    edit_name()
    capture("habit_editor")
    reveal("Save habit")
    tap("Save habit")
    tap("Reading")
    check_text("Last 12 weeks")
    capture("habit_detail")
    tap("Done")
    tap("Edit")
    reveal("10m pass")
    tap("10m pass")
    reveal("Save habit")
    tap("Save habit")
    check_text("+10m Pass")
    capture("habits")
    tap("Today")
    reveal("Reading")
    tap("Reading")
    scroll_top()
    check_text("1 Pass • 10m")
    capture("today")
    tap("Focus Score")
    check_text("Last 7 days")
    capture("focus_score")
    tap("Done")
    reveal("ACTIVE SPACE")
    nodes = nodes_now()
    space_lbl = next((n.get("text") for n in nodes if n.get("text") in ("Study Mode", "Sleep Mode", "School", "Personal", "No active space")), None)
    if space_lbl is None:
        raise RuntimeError("Active space card not found")
    tap(space_lbl)
    check_text("Focus Spaces")
    capture("focus_spaces")
    if any(n.get("text") == "Load Study, Sleep, Personal & School" for n in nodes_now()):
        tap("Load Study, Sleep, Personal & School")
        time.sleep(1)
    capture("focus_spaces_loaded")
    tap("Done")
    reveal("Garden")
    tap("Garden")
    check_text("Focus Garden")
    capture("focus_garden")
    tap("Done")
    tap("Study")
    check_text("Study Dashboard")
    capture("study_dashboard")
    tap("Done")
    tap("Badges")
    check_text("Achievements")
    capture("achievements")
    tap("Done")
    scroll_top()
    tap("1 Pass • 10m")
    check_text("10 min available")
    capture("wallet")
    tap("Done")
    for _ in range(14):
        time.sleep(.7)
        cur = nodes_now()
        hit = next((n for n in cur if n.get("text", "").startswith("▶   Start Focus Session")), None)
        if hit is not None:
            x, y, r, b = map(int, re.findall(r"\d+", hit.get("bounds")))
            adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
            break
        adb("shell", "input", "swipe", "700", "1600", "700", "800", "450")
    else:
        raise RuntimeError("Missing Start Focus Session button")
    time.sleep(1)
    hit2 = next((n for n in nodes_now() if n.get("text", "").startswith("◷")), None)
    if hit2 is not None:
        x, y, r, b = map(int, re.findall(r"\d+", hit2.get("bounds")))
        adb("shell", "input", "tap", str((x+r)//2), str((y+b)//2))
    reveal("15m")
    tap("15m")
    check_text("15 min")
    capture("focus")
    tap("Pomodoro")
    reveal("Start Deep Focus")
    capture("pomodoro")
    tap("Start Deep Focus")
    check_text("FOCUS")
    capture("deep_focus")
    tap("Minimize")
    reveal("C1/4")
    tap("C1/4")
    reveal("End Pomodoro")
    tap("End Pomodoro")
    for page in ["Insights", "Shields"]:
        tap(page)
        capture(page.lower())
    reveal("Child Protection")
    tap("Manage")
    check_text("Child Protection")
    capture("child_protection")
    tap("Done")
    scroll_top()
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
    assert b"mInputShown=true" in adb("shell", "dumpsys", "input_method")
    adb("shell", "input", "text", "I%s")
    check_text("1 / 25 words")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    capture("gate_without_keyboard")
    tap("Exit test")
    check_text("Shields")
    tap("Insights")
    reveal("Monthly Wrapped")
    tap("Monthly Wrapped")
    check_text("Share Monthly Wrapped")
    capture("monthly_wrapped")
    tap("Done")
    reveal("Weekly Report")
    tap("Weekly Report")
    check_text("Weekly Report")
    capture("weekly_report")
    tap("Done")
    reveal("Focus minutes")
    capture("focus_insights")
    reveal("Habit calendar")
    capture("calendar")
    reveal("Screen time")
    adb("shell","input","swipe","720","1650","720","1080","500")
    capture("screen_time")
    tap("Shields")
    reveal("Categories")
    tap("Categories")
    check_text("App categories")
    capture("categories")
    tap("Done")
    reveal("Adaptive")
    tap("Adaptive")
    check_text("Adaptive & Reality Check")
    capture("adaptive_studio")
    reveal("Test reality check overlay")
    tap("Test reality check overlay")
    check_text("Exit preview")
    capture("reality_check")
    tap("Exit preview")
    reveal("Limits")
    tap("Limits")
    check_text("Smart App Limits")
    capture("app_limits")
    tap("Done")
    reveal("Bedtime")
    tap("Bedtime")
    check_text("Bedtime Mode")
    capture("bedtime")
    tap("Done")
    reveal("Intent")
    tap("Intent")
    check_text("Intentional Opens")
    capture("intentions")
    tap("Done")
    reveal("Schedules")
    tap("Schedules")
    capture("schedules")
    tap("Choose apps")
    capture("routine_editor")
    tap("Cancel")
    tap("Done")
    reveal("Settings")
    tap("Settings")
    capture("settings")
    reveal("Floating countdown pill")
    switch_on("Floating countdown pill")
    switch_on("Ask why before entry")
    capture("settings_shields")
    reveal("Open Privacy & Data")
    tap("Open Privacy & Data")
    check_text("Privacy & Data")
    capture("privacy")
    reveal("Open Backup & Restore →")
    tap("Open Backup & Restore →")
    check_text("Backup & Restore")
    capture("backup")
    tap("Done")
    reveal("Settings")
    tap("Settings")
    reveal("Open Diagnostics & recovery")
    tap("Open Diagnostics & recovery")
    check_text("Diagnostics")
    capture("diagnostics")
    tap("Done")
    tap("Shields")
    adb("shell", "input", "swipe", "720", "650", "720", "1850", "300")
    switch_on("App monitoring")
    reveal("Clock")
    tap("Clock")
    tap("3s Bump")
    time.sleep(3)
    adb("shell","am","start","-a","android.intent.action.SHOW_ALARMS")
    found_gate = False
    for _ in range(10):
        time.sleep(1.2)
        cur_nodes = nodes_now()
        if any(n.get("text") == "Why are you opening this app?" for n in cur_nodes):
            found_gate = True
            break
    if not found_gate:
        (out / "alarm_debug.png").write_bytes(adb("exec-out", "screencap", "-p"))
        print("GATE DEBUG visible texts:", [n.get("text") for n in cur_nodes if n.get("text")])
        print("GATE DEBUG monitor svc:", adb("shell", "dumpsys", "activity", "services", pkg).decode()[:2000])
        raise AssertionError("Why are you opening this app?")
    tap("Entertainment")
    time.sleep(4)
    tap("5m")
    time.sleep(3)
    assert b"ty=APPLICATION_OVERLAY" in adb("shell","dumpsys","window","windows")
    widgets = adb("shell", "dumpsys", "appwidget").decode()
    for w in ["ProgressWidget", "ChecklistWidget", "FocusTimerWidget", "ShieldStatusWidget", "HabitCalendarWidget", "PassWalletWidget"]:
        assert w in widgets, f"Widget missing: {w}"
    services = adb("shell", "dumpsys", "package", pkg).decode()
    assert "FocusTileService" in services and "ShieldsTileService" in services, "Quick Settings tiles not registered"
    adb("shell","input","keyevent","KEYCODE_HOME")
    time.sleep(3)
    assert not any(n.get("package")==pkg for n in nodes_now())
except Exception:
    print(adb("logcat", "-b", "crash", "-d").decode()[-5000:])
    raise
