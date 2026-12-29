# WakeDroid X11 integration plan

## Current state

WakeDroid currently has an Android NativeWindow presentation adapter and a Wine runtime installer/probe. It does **not** contain an X11 protocol server, an X11 environment supervisor, or the SysV shared-memory compatibility service required by the selected Proton ARM64EC runtime. Setting DISPLAY alone cannot provide those services.

## Required architecture

1. Host an in-process Android X server whose framebuffer is presented through the existing Android Surface/ANativeWindow path.
2. Start the SysV shared-memory compatibility component with a private Unix-domain socket rooted in app-private storage.
3. Start the X-server Unix-domain socket component and wait for both services to report ready before launching Wine.
4. Set DISPLAY to the server's actual display number and configure the matching XSERVER/SYSVSHM socket paths and runtime library search path.
5. Launch Wine only after readiness checks pass; stop Wine, wineserver, and both services in reverse order on cancellation, surface loss, or process exit.
6. Route Android touch, keyboard, and controller events into the X server; verify focus, pointer capture, resize, and lifecycle.
7. Add a real DirectX translation backend and audio server only after a real X11 window can be created and presented.

## Porting and licensing gate

The reference GameNative implementation uses XServerComponent and SysVSharedMemoryComponent together in its X environment. Its application/runtime code is GPL-3.0. WakeDroid is currently MIT. Do not copy or link GPL implementation code into the MIT project without deliberately changing the project's licensing and providing corresponding source/notices. Prefer a clean-room implementation or a separately distributed GPL-3.0 component with a clearly defined process/socket boundary, after legal review.

## Acceptance tests

- Both Unix sockets are created in app-private storage and become ready before Wine starts.
- A test X11 client connects and creates/maps a window.
- Window pixels reach Android Surface; resize and surface recreation do not crash.
- SysV shared-memory attach/detach and cleanup pass stress tests.
- Wine can create a real window; sanitized logs show no missing X11/SHM libraries.
- Keyboard, pointer, controller, and audio are verified in a real application.
- Alan Wake is tested with user-provided original game files on physical ARM64 hardware.

Until these tests pass, CI green means compilation/regression only and the APK must not be described as playable.
