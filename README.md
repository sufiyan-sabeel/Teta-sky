# teta(∅)-sky

**Personal AI Assistant & Android Agent — Rebranded & Neo-Brutalist Edition**  
**By Umaiz Sufiyan**

![teta(∅)-sky Logo](docs/teta-sky-logo.png)

## Overview

**teta(∅)-sky** is a rebranded, Neo-Brutalist fork of `deepx-jarvis`, designed with **Umaiz Sufiyan** branding, a custom **teta(∅)-sky** adaptive launcher logo, and a bold **Neo-Brutalist Editorial UI** across the entire Jetpack Compose interface.

## What Changed in This Edition

- **Brand Identity:** Rebranded from `Deepx` to **`teta(∅)-sky`** (`com.umaizsufiyan.tetasky`) with creator branding for **Umaiz Sufiyan** across strings, onboarding, settings, privacy policy, notifications, and assistant identity prompts.
- **Custom Logo & Adaptive Icons:**
  - High-resolution logo saved at `docs/teta-sky-logo.png`
  - Vector adaptive icons (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`) using the `∅` sky emblem inside the central 66dp safe zone
  - Legacy square and round launcher PNGs generated for `mdpi`, `hdpi`, `xhdpi`, `xxhdpi`, and `xxxhdpi`
- **Neo-Brutalist UI System:**
  - **Light Palette:** Warm Cream dot-grid canvas (`#F2EEE7`), Paper cards (`#FFFDF9`), thick Ink Black (`#131816`) borders, hard offset drop shadows (`4dp`, zero blur), Acid Lime (`#C7F750`) primary, Mint (`#7AE5C8`) secondary, Amber (`#FBB964`), Lavender (`#C4B5FD`), and Coral (`#F87171`)
  - **Dark Palette:** Deep Ink (`#0D1110`), Graphite cards (`#171C1A`), Acid Lime (`#C7F750`) highlights, Cream ink (`#F2EEE7`)
  - **Typography:** Default `hud` preset pairing **Space Mono Bold** labels with **Manrope** display typography
  - **Components:** Dot-grid backdrop, hard-shadow Neo-Brutalist cards, thick-bordered pill buttons, and creator channel cards
- **GitHub Actions CI APK Workflow:** Ready-to-run workflow at `.github/workflows/android-apk.yml` that builds `assembleSideloadDebug` and uploads `teta-sky-debug-apk`.

## Download (Release APKs)

Grab the APK you need from the **Releases** page:

| APK | ABIs | Use it for |
| --- | --- | --- |
| `teta-sky-sideload-arm64-v8a-release.apk` | `arm64-v8a` | Almost every modern Android phone (smallest download) |
| `teta-sky-sideload-armeabi-v7a-release.apk` | `armeabi-v7a` | Older 32-bit phones |
| `teta-sky-sideload-universal-release.apk` | `arm64-v8a` + `armeabi-v7a` | One file that installs on any ARM phone |

Install: allow "Install unknown apps" for your browser/Files app, then open the APK.
The release APKs are signed with the project's debug certificate unless `SKYDIVE_KEYSTORE_*` signing secrets are set, so keep one build installed (a differently signed build needs an uninstall first).

## How to Build the APK (GitHub Actions — Recommended)

1. Push the repository to GitHub.
2. Open the **Actions** tab in your repository.
3. Run **Release teta(∅)-sky APKs (arm64, armv7, universal)** to build the release APKs and publish them to a GitHub Release.
   Run **Build teta(∅)-sky Android Debug APK** to get a debug APK artifact.

## Local Gradle Build

```bash
chmod +x gradlew
./gradlew assembleSideloadRelease --stacktrace --no-daemon
```

The output APKs are created at:

```
app/build/outputs/apk/sideload/release/teta-sky-sideload-arm64-v8a-release.apk
app/build/outputs/apk/sideload/release/teta-sky-sideload-armeabi-v7a-release.apk
app/build/outputs/apk/sideload/release/teta-sky-sideload-universal-release.apk
```

---

Rebranded & designed by **Umaiz Sufiyan**. Based on the open-source `deepx-jarvis` codebase.
