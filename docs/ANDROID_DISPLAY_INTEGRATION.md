# Android display and input integration plan

## Verified upstream reference

The GameNative Android app provides a concrete implementation pattern for the Wine `winex11` path:

- `com.winlator.xenvironment.components.XServerComponent` starts an in-process X server over a Unix-domain socket using `XConnectorEpoll`.
- `com.winlator.widget.XServerView` is a `SurfaceView` and forwards Android `SurfaceHolder.Callback` lifecycle events to the selected renderer.
- `com.winlator.renderer.ASurfaceRenderer` binds the X server's window/drawable model to an Android `Surface` through JNI and `libasurface_renderer.so`.
- The same view layer exposes an FPS cap hook and handles surface recreation/reattachment.

Reference repository: https://github.com/utkarshdalal/GameNative

This is a real Android presentation path for Wine's X11 windows. It is not the same as a Wine Android driver that renders directly to `ANativeWindow`, and it is not a drop-in single Java class. It depends on the X server protocol implementation, connector, drawable/window model, renderer classes, native library, resources and input plumbing.

## Confirmed Proton host dependency gaps

The CI ELF audit scanned 49 AArch64 ELF objects in the pinned Proton WCP.
The Wine host executable itself requests `/system/bin/linker64` and has only
`libdl.so` and `libc.so` as direct dependencies. However, runtime Wine
modules reference libraries not included in the WCP or guaranteed by Android:

- Display: `libX11.so`, `libXext.so`, `libandroid-sysvshm.so`.
- Audio: `libasound.so`, `libpulse.so`.
- Media: FFmpeg `libavcodec/libavformat/libavutil` and GStreamer libraries.

Wineboot may not load every optional module, but a game session cannot be
considered display/audio-ready until these dependencies are supplied or the
relevant modules are safely disabled/replaced. The full dependency inventory
is emitted by the `verify-proton-arm64ec` workflow artifact.

## Confirmed Proton host dependency gaps

The new CI ELF audit scanned 49 AArch64 ELF objects in the pinned Proton WCP.
The Wine host executable itself requests `/system/bin/linker64` and has only
`libdl.so` and `libc.so` as direct dependencies. However, optional/runtime
Wine modules reference libraries not included in the WCP or guaranteed by the
Android system image:

- Display: `libX11.so`, `libXext.so`, `libandroid-sysvshm.so`.
- Audio: `libasound.so`, `libpulse.so`.
- Media: FFmpeg `libavcodec/libavformat/libavutil` and GStreamer libraries.

This means Wineboot may work without loading those modules, but a game session
cannot be considered display/audio-ready until the dependencies are supplied
or the relevant modules are safely disabled/replaced. The full dependency
inventory is emitted by the `verify-proton-arm64ec` workflow artifact.

**License constraint:** the inspected GameNative repository is GPL-3.0. Copying or adapting its X server/renderer code into a distributed WakeDroid build may make the combined derivative subject to GPL-3.0 source-distribution and notice requirements. Do not copy these classes or native libraries into WakeDroid until the project owner explicitly accepts that licensing model and a complete third-party source/notice plan is in place. The current document uses GameNative as an architectural reference only.

## WakeDroid integration strategy

Keep the product UI as a dedicated Alan Wake launcher. Reuse only the minimum compatible display/runtime components under their original licenses and preserve attribution; do not import GameNative's launcher, container manager or unrelated screens.

1. Pin a known GameNative source revision and inspect all licenses for the X server, connector, renderer and native code.
2. Identify the smallest dependency closure for `XServerComponent`, `XServerView`, `ASurfaceRenderer` and input dispatch.
3. Add a separate `GameDisplayActivity` with a full-screen `SurfaceView`, one X server instance and a controlled session lifecycle.
4. Start the X server on an app-private Unix socket and set the Wine environment's `DISPLAY`/socket variables to that endpoint.
5. Wire touch overlay, keyboard, mouse and Android gamepad events into the X server input device manager.
6. Handle `surfaceCreated`, `surfaceChanged`, `surfaceDestroyed`, pause/resume and process termination without leaving wineserver orphaned.
7. Add an end-to-end X11 smoke test with a tiny Windows GUI app before launching Alan Wake.

## Renderer plan

- Initial compatibility target: Vulkan or SurfaceFlinger-backed renderer, selected only after device capability checks.
- Keep the renderer behind a WakeDroid interface so Vulkan and OpenGL can be selected without changing Wine launch code.
- Do not expose renderer options as functional until they are passed to the renderer and verified on a device.
- Keep a software/low-resolution fallback only if the chosen X server implementation supports it and the measured performance is acceptable.

## Current state

None of the X server or Android display integration above is implemented in WakeDroid yet. The APK now downloads and verifies Proton/FEXCore components, extracts the prefix and runs a Wineboot smoke test through the guarded linker64 launcher. This has compiled in CI but has not yet been tested on a physical Android device. The GameActivity remains a status/smoke-test screen, not a gameplay screen.

## MIT-licensed embedded X server candidate (evaluated 2026-12-30)

The project `nwrkbiz/android-xserver` is an MIT-licensed Java X11 server whose server runs inside an Android View and is designed to be embedded in another Android application. Its README describes a working demo with an embedded FLWM window manager. This makes it a licensing-compatible candidate for a WakeDroid proof of concept without adopting GameNative's GPL-3.0 implementation.

Reference: https://github.com/nwrkbiz/android-xserver

This is **not yet approved as the game display backend**. The public project describes itself as a mostly complete/lightweight X11 implementation and does not establish support for the extensions or graphics path required by Wine/DXVK/Alan Wake. In particular, the README does not demonstrate MIT-SHM, XInput2, RandR, GLX, Vulkan presentation, or high-throughput game rendering. Do not connect Wine to it or label it gameplay-ready until those protocol requirements are audited and a small Windows GUI test is shown on-device.

### Next acceptance checks

1. Pin an exact upstream commit and verify the MIT license and all bundled dependency licenses.
2. Inspect the server's implemented X11 core requests/extensions and determine whether Wine's `winex11` driver can initialize without unsupported extensions.
3. Build a separate Android library module and embed its View in a disposable WakeDroid test Activity; keep it isolated from the production Play path.
4. Verify local app-private Unix-domain socket support. The upstream README's network DISPLAY example is not proof of local Unix-socket support.
5. Add a minimal X11 client test, then a tiny Windows GUI app through the actual Proton/Wine runtime. Capture frames and input round-trips before considering Alan Wake.

Until these checks pass, the current APK remains a launcher/runtime smoke-test build, not a playable game build.
