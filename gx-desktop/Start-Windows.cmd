@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
  py -3 -m venv .venv || goto failed
)
".venv\Scripts\python.exe" -c "from PyQt6.QtWebEngineWidgets import QWebEngineView" >nul 2>&1
if errorlevel 1 (
  ".venv\Scripts\python.exe" -m pip install -r requirements.txt || goto failed
)
".venv\Scripts\python.exe" main.py || goto failed
exit /b 0
:failed
echo Install 64-bit Python 3.11 or newer with the Windows Python launcher and retry.
pause
exit /b 1
