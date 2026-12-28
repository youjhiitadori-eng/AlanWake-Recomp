# WakeDroid runtime status

The launcher is not a verified Alan Wake runtime. Do not publish scaffold builds as gameplay-ready.

Required:
1. Pin and build compatible ARM64 Box64, Wine and Linux environment.
2. Build display and input backend.
3. Implement runner and JNI lifecycle, wire settings and overlay.
4. Smoke test Wine and a Windows test program on Android.
5. Test DXVK, display, input and Alan Wake on a real device.
6. Publish runtime APK only after these checks.

No game assets belong in this repository.
