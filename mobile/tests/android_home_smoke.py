"""Device regression check for an already-installed Nexus debug build."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = os.environ.get("NEXUS_APP_PACKAGE", "com.rrrtech.nexusgx.browser.debug")

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=30)

def node(attribute, value, tap=False, node_class=None):
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline:
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/nexus-home-test.xml")
        except subprocess.TimeoutExpired:
            continue
        root = ET.fromstring(adb("shell", "cat", "/sdcard/nexus-home-test.xml"))
        for n in root.iter("node"):
            if n.get(attribute, "").casefold() == value.casefold() and n.get("enabled") != "false" and (not node_class or n.get("class") == node_class):
                if tap:
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    adb("shell", "input", "tap", str((x1 + x2)//2), str((y1 + y2)//2))
                return n
    raise AssertionError(f"{attribute}={value!r} not found")

def launch_home():
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/com.rrrtech.browser.Browser")
    node("text", "Nexus GX Pro")

def check_download():
    launch_home()
    # Download a small published checksum file, rather than an executable or media stream.
    asset = ("https://github.com/nomirajput280/LiteX-Pro-Browser/releases/download/"
             "nexus-v0.1.0-beta.4/SHA256SUMS.txt")
    node("content-desc", "Downloads", tap=True)
    node("text", "Download link", tap=True)
    node("class", "android.widget.EditText", tap=True)
    adb("shell", "input", "text", asset)
    node("text", "Continue", tap=True)
    node("text", "Save download?")
    node("text", "Unmetered only")
    node("text", "Save", tap=True)
    for attempt in range(10):
        time.sleep(2)
        node("text", "Refresh", tap=True)
        try:
            saved = adb("shell", "cat", "/sdcard/Download/SHA256SUMS.txt")
            if saved.startswith("ed0791007f6b5ce6fbd15e8764250399ca1987e68ef6b965867d3aea3f4a2735  "):
                break
        except subprocess.CalledProcessError:
            pass
    else:
        raise AssertionError("Public download did not return the expected file")
    node("text", "Open file")
    adb("shell", "input", "keyevent", "4")
    node("text", "Nexus GX Pro")
    print("Direct download saved the expected public checksum file and can be opened from the Download Center.")

def check_noor():
    launch_home()
    node("content-desc", "Noor360 Pro", tap=True)
    node("text", "https://noor360.pro/")
    node("content-desc", "Home", tap=True)
    node("text", "Nexus GX Pro")
    print("Noor360 Home shortcut opens its canonical HTTPS address.")

def check_core():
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

def check_search():
    launch_home()
    node("content-desc", "Search engine: Nexus")
    node("class", "android.widget.EditText", tap=True)
    adb("shell", "input", "text", "Noor360")
    node("content-desc", "Search", tap=True)
    node("text", "‹     Nexus Search")
    node("text", "Noor360 Pro", node_class="android.widget.TextView")
    node("text", "Search Wikipedia references")
    print("Nexus default search stays in the app and matches Noor360 Pro.")
    node("class", "android.widget.EditText", tap=True)
    adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
    for _ in range(len("Noor360")):
        adb("shell", "input", "keyevent", "KEYCODE_DEL")
    adb("shell", "input", "text", "Pakistan")
    node("text", "Search", tap=True)
    node("text", "Search Wikipedia references", tap=True)
    node("text", "Pakistan", node_class="android.widget.TextView")
    print("Wikipedia references render inside the Nexus results screen.")

def check_owned_index():
    launch_home()
    node("class", "android.widget.EditText", tap=True)
    adb("shell", "input", "text", "fateh%sepisode%s92")
    node("content-desc", "Search", tap=True)
    node("text", "Nexus Index · official sources")
    node("text", "Sultan Muhammad Fateh · Season 4 Episode 92 (TRT 1)")
    node("text", "Sources: All", tap=True)
    node("text", "Audio", tap=True)
    node("text", "No local Nexus results for this filter.")
    node("text", "Sources: Audio", tap=True)
    node("text", "Media", tap=True)
    node("text", "Sultan Muhammad Fateh · Season 4 Episode 92 (TRT 1)")
    print("Nexus Android displays the official episode and filters results locally.")

if __name__ == "__main__":
    phase = os.environ.get("NEXUS_SMOKE_PHASE", "all")
    assert phase in {"core", "downloads", "search", "noor", "updates", "owned-index", "all"}
    if phase == "owned-index":
        check_owned_index()
    if phase == "search":
        check_search()
    if phase in {"downloads", "all"}:
        check_download()
    if phase == "noor":
        check_noor()
    if phase == "updates":
        launch_home()
        node("content-desc", "Browser menu", tap=True)
        node("text", "Settings", tap=True)
        node("text", "Check for updates   ›", tap=True)
        node("text", "Nexus updates")
        node("text", "Open releases")
        node("text", "Cancel", tap=True)
        print("Sideloaded build offers an explicit GitHub release check without installing anything.")
    if phase in {"core", "all"}:
        check_core()
