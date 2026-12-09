"""Validate Android-managed queue recovery and fresh retry against a pinned HTTPS fixture."""
from __future__ import annotations

import os
import subprocess
import time

import re
import xml.etree.ElementTree as ET

PACKAGE = "com.rrrtech.nexusgx.browser.debug"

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

ASSET = ("https://github.com/nomirajput280/LiteX-Pro-Browser/releases/download/"
         "nexus-v0.1.0-beta.4/SHA256SUMS.txt")
EXPECTED = "ed0791007f6b5ce6fbd15e8764250399ca1987e68ef6b965867d3aea3f4a2735  "
FILE = "/sdcard/Download/SHA256SUMS.txt"


def enqueue():
    node("text", "Download link", tap=True)
    node("class", "android.widget.EditText", tap=True)
    adb("shell", "input", "text", ASSET)
    node("text", "Continue", tap=True)
    node("text", "Save download?")
    node("text", "Unmetered only")
    node("text", "Save", tap=True)


def wait_for_content(path_expr):
    deadline = time.monotonic() + 65
    while time.monotonic() < deadline:
        try:
            if adb("shell", "cat", path_expr).startswith(EXPECTED):
                return
        except subprocess.CalledProcessError:
            pass
        time.sleep(2)
    raise AssertionError("Did not receive expected HTTPS bytes: " + path_expr)


def recovery():
    launch_home()
    node("content-desc", "Downloads", tap=True)
    try:
        adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
        adb("shell", "svc", "wifi", "disable")
        adb("shell", "svc", "data", "disable")
        time.sleep(4)
        enqueue()
        time.sleep(3)
        # Reopen the Activity while offline; the tracked task should survive dismissal.
        launch_home()
        node("content-desc", "Downloads", tap=True)
        node("text", "SHA256SUMS.txt")
        assert adb("shell", f"if test -s {FILE}; then echo yes; else echo no; fi").strip() == "no"
    finally:
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
        adb("shell", "svc", "data", "enable")
        adb("shell", "svc", "wifi", "enable")
    wait_for_content(FILE)
    node("text", "Refresh", tap=True)
    node("text", "Open file")
    print("A queued HTTPS download survived Activity restart offline and completed after connectivity returned.")


def retry():
    launch_home()
    node("content-desc", "Downloads", tap=True)
    enqueue()
    wait_for_content(FILE)
    node("text", "Refresh", tap=True)
    node("text", "Open file")
    enqueue()
    # The second request fails safely instead of overwriting the existing file.
    time.sleep(5)
    node("text", "Refresh", tap=True)
    node("text", "A file with this name already exists.")
    node("text", "Retry from start", tap=True)
    node("text", "Start a fresh copy?")
    node("text", "Start", tap=True)
    wait_for_content("/sdcard/Download/SHA256SUMS-retry-*.txt")
    assert adb("shell", "cat", FILE).startswith(EXPECTED)
    print("Duplicate destination was not overwritten; manual retry saved verified bytes to a fresh path.")


{"offline": recovery, "retry": retry}[os.environ["NEXUS_DOWNLOAD_PHASE"]]()
