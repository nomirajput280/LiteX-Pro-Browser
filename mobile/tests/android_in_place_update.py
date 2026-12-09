"""Test an in-place Android APK update, never clearing app storage."""
import sys
from android_home_smoke import PACKAGE, adb, node

URL = "https://example.com/"
COMPONENT = PACKAGE + "/com.rrrtech.browser.Browser"

def launch_article():
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", URL, "-n", COMPONENT)
    node("text", "Example Domain")

def text_picker():
    node("content-desc", "Browser menu", tap=True)
    node("content-desc", "More tools", tap=True)
    node("content-desc", "Page text", tap=True)

def version(code):
    dump = adb("shell", "dumpsys", "package", PACKAGE)
    assert f"versionCode={code} " in dump, f"Expected installed version code {code}"

assert len(sys.argv) == 3, "Pass the old and new signed APKs"
assert "Success" in adb("install", sys.argv[1])
version(5)
launch_article()
text_picker()
node("text", "130%", tap=True)
node("content-desc", "Browser menu", tap=True)
node("content-desc", "Add bookmark", tap=True)
adb("shell", "am", "force-stop", PACKAGE)

assert "Success" in adb("install", "-r", sys.argv[2])
version(6)
launch_article()
text_picker()
assert node("text", "130%").get("checked") == "true", "Page text setting lost"
node("text", "Cancel", tap=True)
node("content-desc", "Browser menu", tap=True)
node("content-desc", "Bookmarks", tap=True)
node("text", URL)
print("In-place signed APK update from code 5 to 6 preserved text size and bookmark.")
