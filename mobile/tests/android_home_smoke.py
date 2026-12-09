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
            if n.get(attribute, "").casefold() == value.casefold() and n.get("enabled") != "false":
                if tap:
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    adb("shell", "input", "tap", str((x1 + x2)//2), str((y1 + y2)//2))
                return n
    raise AssertionError(f"{attribute}={value!r} not found")

adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "am", "start", "-W", "-n", PACKAGE + "/com.rrrtech.browser.Browser")
node("text", "Nexus GX Pro")
node("content-desc", "YouTube")
node("content-desc", "Tabs", tap=True)
node("text", "Normal")
node("text", "Incognito")
node("text", "Grid", tap=True)
node("text", "List", tap=True)
node("text", "New tab", tap=True)
node("text", "2")
node("content-desc", "Browser menu", tap=True)
node("content-desc", "More tools", tap=True)
node("content-desc", "QR scanner")
node("text", "Cancel", tap=True)
node("content-desc", "Browser menu", tap=True)
node("text", "Close tab", tap=True)
node("text", "1")
node("text", "Nexus GX Pro")
print("Nexus Home, shortcuts, tabs, grid/list, and More Tools verified.")

# Use a public, non-authenticated test page and an empty emulator profile.
component = PACKAGE + "/com.rrrtech.browser.Browser"
url = "https://example.com/"
adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", url, "-n", component)
node("text", "Example Domain")

def tools():
    node("content-desc", "Browser menu", tap=True)
    node("content-desc", "More tools", tap=True)

tools()
node("content-desc", "Fit page", tap=True)
node("text", "Example Domain")
tools()
node("content-desc", "Page text", tap=True)
assert node("text", "110% (Default)").get("checked") == "true", "Fresh default should be 110%"
node("text", "100% (Original)")
node("text", "80%", tap=True)
node("text", "Example Domain")
tools()
node("content-desc", "Page text", tap=True)
assert node("text", "80%").get("checked") == "true", "Page text size not selected after reopening"
node("text", "100% (Original)", tap=True)
tools()
node("content-desc", "Page text", tap=True)
assert node("text", "100% (Original)").get("checked") == "true", "Explicit 100% choice should be preserved"
node("text", "Cancel", tap=True)
tools()
node("content-desc", "Read later", tap=True)
node("text", "SAVE THIS PAGE", tap=True)
tools()
node("content-desc", "Read later", tap=True)
node("text", url, tap=True)
node("text", "REMOVE", tap=True)
tools()
node("content-desc", "Read later", tap=True)
node("text", "No saved pages. Open a website to add it.")
node("text", "CLOSE", tap=True)
node("content-desc", "Home", tap=True)
node("text", "Nexus GX Pro")
print("HTTPS page, Fit page, saved text-size choice and Read later save/remove checked.")

node("content-desc", "Noor360 Pro", tap=True)
node("text", "https://noor360.pro/")
node("content-desc", "Home", tap=True)
node("text", "Nexus GX Pro")
print("Noor360 Home shortcut opens its canonical HTTPS address.")
