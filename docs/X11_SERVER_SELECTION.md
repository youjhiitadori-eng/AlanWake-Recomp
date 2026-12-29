# WakeDroid display-server selection record

Date: 2026-12-29

## Decision

Do not change the WakeDroid project license and do not vendor a display server yet. Keep the current MIT license until the project owner explicitly approves a licensing change. A GPL component must not be copied into the current source tree under the MIT project's existing notices.

## Candidates evaluated

### Termux:X11 / Xlorie

- Upstream: https://github.com/termux/termux-x11
- Upstream describes it as a fully fledged X server built with the Android NDK.
- Upstream is GPL-3.0.
- This is the strongest technical candidate for a modern X11 server, but embedding its code into WakeDroid requires an explicit GPL-3.0 licensing decision and preservation of the complete corresponding-source and third-party notices.
- Do not assume that merely launching its companion APK or shell package is an acceptable integrated-app solution.

### Android-XServer (nwrkbiz)

- Upstream: https://github.com/nwrkbiz/android-xserver
- Repository metadata identifies the project as MIT licensed.
- It is a Java X11 server that can be hosted in an Android View.
- The implementation is an older, partial X11 server. The upstream project description documents missing protocol features/extensions, including RENDER and RandR. It is therefore suitable only as a protocol/display proof-of-concept, not as an assumed production server for Wine + DXVK or Alan Wake.
- MIT compatibility does not establish technical compatibility.

## Required next engineering gate

Before enabling Wine or importing a multi-gigabyte game folder:

1. Build a standalone X11 client/server smoke test against the selected server.
2. Verify X11 setup/authentication, window creation, map/unmap, configure/resize, expose/damage, keyboard, pointer, and focus.
3. Verify the exact X extensions required by the chosen Wine/renderer stack. Do not infer support from a successful socket connection.
4. Verify SysV shared-memory behavior separately; an X server socket is not a SysV SHM service.
5. Present actual X client pixels through WakeDroid's existing ANativeWindow backend.
6. Only then connect Wine startup and add an end-to-end Windows GUI test.

## Current status

WakeDroid still has no integrated X11 server or SysV shared-memory server. Its existing X11Environment class only checks endpoint sockets and creates environment variables. DisplayProbeView draws a diagnostic grid; it does not display X11/Wine frames. NativeBridge.launch deliberately fails closed because the Android execution adapter is not implemented. No gameplay claim is valid until the acceptance tests in X11_INTEGRATION_PLAN.md pass.
