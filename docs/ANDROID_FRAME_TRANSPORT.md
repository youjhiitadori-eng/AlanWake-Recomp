# WakeDroid Android frame transport contract

This document defines the boundary between a future Wine-side frame producer and the existing Android Surface renderer. It is an integration contract, not evidence that a Wine producer already exists.

## Connection

- Transport: local abstract-namespace Unix domain stream socket (AF_UNIX/SOCK_STREAM).
- Current Android socket name: `wakedroid-frame-<app uid>`.
- Abstract socket address begins with a NUL byte; do not create a filesystem socket path.
- Android accepts a peer only when `SO_PEERCRED` reports the same UID as WakeDroid.
- One client connection is consumed at a time. EOF, disconnect, or malformed data ends that connection; a new connection starts with a fresh decoder.
- The Android Surface must be attached before the socket is opened.

## Wire format: WDRG v1

All integer fields are unsigned 32-bit little-endian. Each frame is one 24-byte header followed immediately by tightly packed RGBA8 pixels.

| Byte offset | Size | Meaning |
| ---: | ---: | --- |
| 0 | 4 | ASCII magic `WDRG` |
| 4 | 4 | Protocol version, exactly `1` |
| 8 | 4 | Frame width |
| 12 | 4 | Frame height |
| 16 | 4 | Row stride in bytes, exactly `width * 4` |
| 20 | 4 | Payload size, exactly `stride * height` |
| 24 | variable | RGBA8 pixel payload, row-major |

Validation limits currently enforced by the Android decoder:
- Width and height must be in the range 1..4096.
- Total pixel count must not exceed 8,388,608 (8 Mi pixels).
- Payload size must exactly match the dimensions and stride.
- No padding between rows, no trailing bytes within a frame.
- Multiple complete frames may be concatenated in one stream; header and payload may arrive split across arbitrary reads.

The producer must handle partial writes and must not assume one `write()` equals one frame. It should keep the stream open while producing frames and stop cleanly when the peer closes it.

## Pixel orientation and presentation

- Pixel format: 8-bit R, G, B, A in memory order.
- Row zero is the first row supplied to the renderer. The current GLES quad maps the source with a vertical texture-coordinate flip; verify orientation with a color-bar test when the producer is implemented.
- The Android renderer scales to fit while preserving aspect ratio and letterboxes/pillarboxes as needed.
- Current queue is latest-frame-wins: a newly published frame replaces an older pending frame rather than building an unbounded latency queue.

## Lifecycle and errors

- Attach the Android Surface, then start the socket listener.
- Connect a producer using the app UID's abstract socket name.
- On surface destruction, stop the socket transport before stopping the renderer.
- A malformed header poisons only the current stream. Disconnect and reconnect to reset decoder state.
- A peer from a different UID is rejected.
- The current implementation does not authenticate the content beyond same-UID peer credentials and protocol validation. Do not expose this socket outside the app's local runtime.
- Frame delivery is not input, audio, window management, or a Wine X11 driver.

## Producer acceptance test

Before connecting Wine, a small same-UID test producer should:
1. Connect to `wakedroid-frame-<uid>`.
2. Send a 2x2 RGBA test pattern using WDRG v1.
3. Send frames using deliberately fragmented writes (for example 1, 3, 7, then remaining bytes).
4. Send several frames in one connection and verify the newest frame is displayed.
5. Disconnect mid-header and mid-payload, reconnect, and verify the next valid stream is accepted.
6. Verify oversized dimensions, wrong magic/version, wrong stride and wrong payload size are rejected.

Only after this passes should a Wine-side capture/presentation adapter be attempted.

## Standalone smoke producer

`tools/frame_transport_smoke.cpp` is a tiny same-UID diagnostic sender. It creates 120 changing 2x2 test frames, deliberately fragments each frame across multiple writes, and closes cleanly. It does not read game memory or capture Wine output.

Example cross-compile from a Linux host with Android NDK installed (adjust the NDK path and API level to the installed toolchain):

```sh
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang++" \
  -std=c++17 -O2 -Wall -Wextra tools/frame_transport_smoke.cpp \
  -o frame_transport_smoke
adb push frame_transport_smoke /data/local/tmp/
adb shell chmod 755 /data/local/tmp/frame_transport_smoke
```

Open WakeDroid's GameActivity so its Surface and frame socket are active, then run:

```sh
adb shell /data/local/tmp/frame_transport_smoke
```

Expected sender output: `Sent 120 fragmented WDRG v1 test frames; disconnect complete.` The Android display should show a small changing 2x2 color pattern scaled to fit. If the socket connection fails, verify that GameActivity is still foregrounded and that the process runs under the same Android UID; a shell-launched process normally has a different UID and will be rejected by the server's `SO_PEERCRED` check. For an actual same-UID test, launch the helper as an app child process or temporarily use an in-app instrumentation test. Do not weaken the UID check for production.
