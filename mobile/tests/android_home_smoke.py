"""Device regression check for an already-installed Nexus debug build."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.rrrtech.nexusgx.browser.debug"

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True)

def node(attribute, value, tap=False):
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline:
        adb("shell", "uiautomator", "dump", "/sdcard/nexus-home-test.xml")
        root = ET.fromstring(adb("shell", "cat", "/sdcard/nexus-home-test.xml"))
        for n in root.iter("node"):
            if n.get(attribute) == value and n.get("enabled") != "false":
                if tap:
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    adb("shell", "input", "tap", str((x1 + x2)//2), str((y1 + y2)//2))
                return
    raise AssertionError(f"{attribute}={value!r} not found")

adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "am", "start", "-W", "-n", PACKAGE + "/com.rrrtech.browser.Browser")
node("text", "NEXUS GX PRO")
node("text", "YouTube")
node("text", "New tab", tap=True)
node("text", "2", tap=True)
node("text", "Nexus Home")
adb("shell", "input", "keyevent", "4")
node("content-desc", "Browser menu", tap=True)
node("text", "Close tab", tap=True)
node("text", "1")
node("text", "NEXUS GX PRO")
print("Native home, shortcuts, new tabs and switching controls verified.")
