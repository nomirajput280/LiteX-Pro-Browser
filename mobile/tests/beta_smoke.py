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

package = "com.rrrtech.nexusgx.browser.debug"
activity = package + "/com.rrrtech.browser.Browser"
adb("install", "-r", "beta.apk")
adb("shell", "am", "start", "-W", "-n", activity)
find("Browser menu", "content-desc", True)
find("New tab", tap=True)
find("2", tap=True)
find("Tabs")
adb("shell", "input", "keyevent", "4")
find("Browser menu", "content-desc", True)
find("Close tab", tap=True)
find("1")

# Query the debug WebView's document title through its local inspection socket.
from urllib.request import urlopen
import json

url = "https://github.com/nomirajput280/LiteX-Pro-Browser"
adb("shell", "am", "force-stop", package)
adb("shell", "am", "start", "-W", "-n", activity, "-a", "android.intent.action.VIEW", "-d", url)
pid = adb("shell", "pidof", package).strip()
adb("forward", "tcp:9222", "localabstract:webview_devtools_remote_" + pid)
pages = []
for attempt in range(45):
    try:
        with urlopen("http://127.0.0.1:9222/json/list", timeout=2) as response:
            pages = json.load(response)
        if any(p.get("url", "").rstrip("/") == url and "LiteX-Pro-Browser" in p.get("title", "") and "GitHub" in p.get("title", "") for p in pages):
            print("Verified GitHub repository page title", flush=True)
            break
    except (OSError, ValueError):
        pass
    time.sleep(2)
else:
    print([(p.get("title"), p.get("url")) for p in pages])
    raise AssertionError("Could not confirm the HTTPS page title")
