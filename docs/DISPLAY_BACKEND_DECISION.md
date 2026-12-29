# Display backend decision

WakeDroid retains MIT for its own code. No GameNative application source or proprietary shim is imported.

Research candidates: X.Org Xwayland (MIT, preserve upstream notices), Valve gamescope (BSD-2-Clause), and independently authored Android Surface integration. These are candidates only, not bundled or validated. Avoid GameNative-specific patches until provenance and licensing are established. Wine X11 client libraries and server must be compatible with Android Bionic ARM64. A desktop Linux binary is not assumed usable.

Gate 1: reproduce an ARM64 Android-compatible build from pinned source with license notices and dependency manifest. Gate 2: prove X11 connection from Wine. Gate 3: present frames on Android Surface and forward input. Gate 4: audio and 32-bit FEX execution. Gate 5: user-owned Alan Wake files and physical-device gameplay.

Current APK is an installer and smoke test only. Do not claim gameplay or renderer readiness from CI compilation. Record device model, Android version, ABI, runtime version and Wineboot log on physical-device test.

References: https://gitlab.freedesktop.org/xorg/xserver ; https://github.com/ValveSoftware/gamescope ; https://github.com/utkarshdalal/GameNative/blob/master/THIRD_PARTY_NOTICES
