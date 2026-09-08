# LiteX Pro Desktop Bootstrap

This directory is the desktop integration boundary for Windows, macOS and Linux.

## Important

Chromium is **not vendored** into this repository. The Chromium source tree is a large external dependency and should be pinned to a reviewed revision in the build environment.

Official Chromium documentation confirms that Chromium supports Windows, Mac and Linux builds and uses `depot_tools` for source checkout/build management.

## Bootstrap

Linux:
```bash
./desktop/scripts/bootstrap-linux.sh
```

macOS:
```bash
./desktop/scripts/bootstrap-macos.sh
```

Windows PowerShell:
```powershell
./desktop/scripts/bootstrap-windows.ps1
```

The bootstrap scripts only prepare the Chromium source/build workspace. They do not claim that the resulting tree is a finished LiteX browser yet.

## Target architecture

```text
LiteX Desktop Shell
  |
  +-- BrowserController
  +-- TabManager
  +-- WorkspaceManager
  +-- DownloadManager
  +-- PrivacyManager
  +-- CredentialManager
  +-- AIService
  +-- SyncService
  |
  +-- Chromium Content/Browser APIs
```

The next desktop implementation stage is to connect the LiteX shell to the pinned Chromium revision and add the browser-window/tab lifecycle around Chromium's content APIs.
