"""Entry point for the Windows Start menu shortcut and the installed renderer test."""
import ctypes
import runpy
import sys
import traceback
from pathlib import Path

root = Path(__file__).resolve().parent
sys.path[:0] = [str(root / "app"), str(root / "packages")]
try:
    runpy.run_path(str(root / "app" / "main.py"), run_name="__main__")
except Exception:
    if "--verify-renderer" in sys.argv:
        traceback.print_exc()
    else:
        ctypes.windll.user32.MessageBoxW(None, "Nexus GX Pro could not start. Run Setup again to repair the browser.\n\n" + traceback.format_exc(limit=1), "Nexus GX Pro", 0x10)
    sys.exit(1)
