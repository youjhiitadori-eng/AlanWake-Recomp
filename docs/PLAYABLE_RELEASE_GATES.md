# WakeDroid playable release gates

- launcher-only: Android UI and installer; never label as playable.
- runtime-bundled: verify actual runtime contents and licenses; not automatically playable.
- playable-candidate: requires device evidence and original game files.

## Mandatory gates
1. Build and verify application ID, native libraries, SHA-256 and size.
2. Verify runtime hashes and wineboot on a physical arm64 device.
3. Test a real Wine window, resizing and lifecycle with a licensed X11-compatible backend.
4. Verify pointer, keyboard and controller input in Wine.
5. Test DirectX translation before Alan Wake; record renderer and driver.
6. Verify Wine audio playback.
7. Test user-owned original game files: menu, gameplay, input, audio and sustained run.
8. Publish exact commit, device, Android version, renderer, sanitized logs and known limitations.

CI success proves only executed steps. Never infer gameplay or performance from APK size or compilation. Do not distribute proprietary game content.
