# Runtime tooling

Run: python3 tools/validate_runtime.py app/src/main/assets/runtime/alanwake-runtime.zip

The validator checks ZIP paths, payload SHA-256 coverage, and binary magic. It does not prove ARM64 architecture, dynamic dependencies, Wine execution or Android compatibility.

Do not package game assets. Do not publish a gameplay-ready APK without a real-device smoke test.
