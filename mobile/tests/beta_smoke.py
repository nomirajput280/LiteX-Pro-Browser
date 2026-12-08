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

# Load a small HTTPS document served by the same public repository as the APK.
# The file can be rendered as plain text even when the browser exposes no title.
url = "https://raw.githubusercontent.com/nomirajput280/LiteX-Pro-Browser/36ff0e379e77e90fdd11f8e94a8eb03b02332436/mobile/iOS/project.yml"
adb("shell", "am", "force-stop", package)
adb("shell", "am", "start", "-W", "-n", activity, "-a", "android.intent.action.VIEW", "-d", url)
for attempt in range(20):
    adb("shell", "uiautomator", "dump", "/sdcard/page.xml")
    page = adb("shell", "cat", "/sdcard/page.xml")
    if "MARKETING_VERSION" in page:
        print("Verified HTTPS document contents", flush=True)
        break
    time.sleep(2)
else:
    print(page[:18000], flush=True)
    raise AssertionError("HTTPS document was not rendered")
