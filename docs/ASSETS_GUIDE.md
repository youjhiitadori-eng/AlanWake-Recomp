# WakeDroid artwork guide

WakeDroid does not bundle Alan Wake screenshots, character portraits, or the original game logo. Supply artwork you are entitled to use.

## Files

Copy these into `app/src/main/assets/alanwake/` before building:

- `background_gameplay.jpg` — screenshot captured from your own legal game copy.
- `logo_alanwake.png` — logo artwork you are licensed or otherwise authorized to use.
- `character_alan.png` — portrait you are authorized to use.

The launcher loads the background and logo at runtime. Missing files use a built-in dark flashlight-style placeholder. The APK icon currently uses an original WakeDroid “AW” placeholder. Android launcher icons are compiled resources, so `character_alan.png` must be converted locally into adaptive icon resources before building; the app cannot dynamically replace its installed icon from assets.

## Capture and add

1. Launch your own legal Alan Wake copy.
2. On Steam, press F12 (default screenshot key) to capture gameplay.
3. Save/copy the image as `background_gameplay.jpg`.
4. Obtain logo/portrait artwork only from a press kit or another source whose license permits your intended use. Press-kit availability does not automatically grant redistribution rights.
5. Place the files in `app/src/main/assets/alanwake/` and build.

## Public repository safety

Do not commit copyrighted screenshots, logos, or portraits to a public GitHub repository without explicit redistribution rights. Git ignores `*.jpg` and `*.png` in this folder; keep the `.nomedia` marker and this guide.
