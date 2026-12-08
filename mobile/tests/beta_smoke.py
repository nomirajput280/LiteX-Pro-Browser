import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True)

def find(label, attribute="text", tap=False):
    deadline = time.monotonic() + 90
    while time.monotonic() < deadline:
        adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
        root = ET.fromstring(adb("shell", "cat", "/sdcard/window.xml"))
        for node in root.iter("node"):
            if node.get(attribute) == label:
                if tap:
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                    adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
                print("Verified", label, flush=True)
                return
        time.sleep(1)
    print(ET.tostring(root, encoding="unicode")[:18000], flush=True)
    raise AssertionError(label)

adb("install", "-r", "beta.apk")
adb("shell", "am", "start", "-W", "-n", "com.rrrtech.nexusgx.browser.debug/com.rrrtech.browser.Browser", "-a", "android.intent.action.VIEW", "-d", "https://example.com/")
find("1", tap=True)
for attempt in range(8):
    xml = adb("shell", "uiautomator", "dump", "/sdcard/tabs.xml")
    if 'text="Example Domain"' in adb("shell", "cat", "/sdcard/tabs.xml"):
        break
    adb("shell", "input", "keyevent", "4")
    time.sleep(3)
    find("1", tap=True)
find("Example Domain", tap=True)
find("Browser menu", "content-desc", True)
find("New tab", tap=True)
find("2", tap=True)
find("Tabs")
adb("shell", "input", "keyevent", "4")
find("Browser menu", "content-desc", True)
find("Close tab", tap=True)
find("1", tap=True)
find("Example Domain")
