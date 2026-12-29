# WakeDroid display-server selection record

Date: 2026-12-29

## Decision

Do not change the WakeDroid project license and do not vendor a display server yet. Keep the current MIT license until the project owner explicitly approves integrating code under additional copyleft terms. Preserve each component's own license and notices; do not relabel third-party code as MIT.

## Candidates evaluated

### BionicX embedded X server

- Upstream: https://github.com/taowen/bionicx
- Provides an in-process Android X server and renderer derived from Winlator, with X11 sockets, MIT-SHM, XInput, XRandR, GLX, and Android OpenGL ES rendering components.
- Its repository explicitly identifies the Android X server/renderer as LGPL-2.1 and includes a NOTICE describing the Winlator-derived source snapshot.
- This is currently the strongest integrated technical candidate found for a single-app architecture. It is not approved for vendoring yet: integrating it requires the project owner to explicitly accept the LGPL-2.1 component and the corresponding source, relinking, attribution, and notice obligations. The BionicX repository also warns that uncommon X11 extensions, audio, GPU APIs, and application-specific behavior still need verification.
- Do not copy code or change project licensing until that approval is explicit.

### Termux:X11 / Xlorie

- Upstream: https://github.com/termux/termux-x11
- Upstream describes it as a fully fledged X server built with the Android NDK.
- Upstream is GPL-3.0.
- This is a strong technical candidate for a modern X11 server, but embedding its code into WakeDroid requires an explicit GPL-3.0 licensing decision and preservation of the complete corresponding-source and third-party notices.
- Do not assume that merely launching its companion APK or shell package is an acceptable integrated-app solution.

### Android-XServer (nwrkbiz)

- Upstream: https://github.com/nwrkbiz/android-xserver
- Repository metadata identifies the project as MIT licensed.
- It is a Java X11 server that can be hosted in an Android View.
- The implementation is an older, partial X11 server. It is suitable only as a protocol/display proof-of-concept, not as an assumed production server for Wine + DXVK or Alan Wake.
- MIT compatibility does not establish technical compatibility.

### XSDL / xserver-xsdl

- Upstream: https://github.com/pelya/xserver-xsdl
- This is an Android port of X.Org using SDL and includes shared-memory transport.
- Its upstream documentation explicitly lists no OpenGL hardware acceleration and no XRANDR support, so it is not a viable primary path for the intended accelerated game renderer without substantial replacement work.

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
