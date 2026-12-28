# Alan Wake dedicated runtime test
Status: blocked; this commit does not run Wine or provide a display driver.

1. Use a legally obtained PC copy of Alan Wake; never commit the EXE or game assets.
2. Select its folder through the app SAF picker. Verify the EXE and required data are present; copy locally only with user permission.
3. Stage genuine Android-compatible ARM64 Wine 9.x, Box64, DXVK D3D10 (32-bit DLLs for a 32-bit game), and minimal ARM64 rootfs with the correct multiarch libraries. Check licenses, hashes, ELF machine, and Windows DLL PE machine before packaging.
4. Build a compatible Wine display/input driver, connect it to ANativeWindow, and integrate the process environment, rootfs paths, Box64 loader, and 32-bit guest libraries. The surface ownership wrapper and input callback are not drivers.
5. Capture Wine/Box64 stdout and stderr in app-private storage. Record device, GPU, renderer, resolution, runtime versions, exit code and last log lines. Avoid uploading private game data.
6. On real hardware: test launch, title screen, keyboard/mouse, touch mapping, gamepad, flashlight, dodge, fullscreen, background/resume, Vulkan failure handling and clean shutdown. Mark each pass only after observing it.
7. Do not claim gameplay success or publish a playable APK until the real process reaches gameplay on-device.
