# LiteX Pro v7.0 — Complete Source Baseline

This release packages the existing Android browser plus the Pro domain foundation and a desktop host boundary.

## Included
- Existing Android browser features.
- WebKit upgraded to 1.17.0.
- Workspace model.
- Tab-group model.
- Browser repository abstraction.
- Session snapshot/restore model.
- JSON export.
- Sync service abstraction.
- Provider-independent AI service.
- Desktop CMake host.
- Existing Chromium bootstrap scripts.

## Build
Android:
```bash
./gradlew assembleDebug
```

Desktop host:
```bash
cmake -S desktop -B desktop/build
cmake --build desktop/build
```

## Important release limitation
A production Chromium browser cannot honestly be declared complete until the pinned Chromium source revision is fetched, patched, built, tested and packaged on each OS. The repository deliberately does not embed that multi-gigabyte external source tree.

The Android project is the directly buildable application target in this package; desktop is the source/build boundary for the Chromium integration.
