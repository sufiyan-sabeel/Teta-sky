<div align="center">

<img src="docs/teta-sky-logo.png" alt="teta(∅)-sky logo" width="200" />

# teta(∅)-sky

**An Android AI assistant that talks, sees the screen and acts on your phone.**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9336)-3DDC84?logo=android&logoColor=white)](#requirements)
[![Version](https://img.shields.io/badge/version-0.0.1%20(build%2070)-8B5CF6)](https://github.com/sufiyan-sabeel/Teta-sky/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](#tech-stack)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)](#tech-stack)
[![Release APKs](https://img.shields.io/badge/Download-Release%20APKs-16A34A)](https://github.com/sufiyan-sabeel/Teta-sky/releases/latest)

</div>

---

## About

**teta(∅)-sky** is a personal AI assistant for Android, built by **Umaiz Sufiyan** on top of the open-source `deepx-jarvis` codebase and rebranded with a Neo-Brutalist look.

It is not just a chat window. It can **listen** (real-time duplex voice), **see** (reads the accessibility tree and OCRs the screen), **act** (taps, swipes, types and opens apps for you) and **remember** (SQLite memory), while showing a live 3D companion on screen. It works with a cloud brain (Gemini Live / free-tier LLM APIs) and can also fall back to an on-device LiteRT-LM model.

> **Who is it for?** Anyone who wants hands-free control of their phone: accessibility users, power users who automate repetitive taps, and developers experimenting with on-device AI agents.

---

## Features

| | |
| --- | --- |
| **Real-time voice** | Gemini Live duplex voice over WebSocket with an HTTP SSE fallback chain, wake word, Hinglish / Devanagari support, barge-in and interruption handling. |
| **Screen control** | Accessibility service reads the screen tree; taps by text, Hinglish or Devanagari (`CrossScriptMatcher`), swipe, type, back/home, wait for text. On-device OCR (Latin + Devanagari) for images and canvas screens. |
| **Visual guidance** | Click-through overlay draws 3-pass contrast-safe strokes, Bezier flight trails and numbered badges (`1…48`) over the live screen. |
| **3D companions** | Six Blender-rendered companions (Aura, Winged Visor, Aero, Nova, Lumi, Pulse) with animated states and a calm mouth-only equaliser while speaking. |
| **Automation** | Macro & routine studio (Morning Briefing, Cinema Mode, Focus Mode, Sleep Mode), timers and alarms, torch, system panels — triggered by voice, chat or MCP. |
| **Memory** | SQLite (WAL) memory with secret blocking, so the assistant recalls what you told it. |
| **MCP bridge** | Local loopback MCP server (76 tools) that pairs with Antigravity, Claude Code, OpenCode, Codex and DeepSeek Harness. |
| **Safety** | Single-use human approval tokens for outbound messages and deletions, password / PIN / OTP field masking, untrusted screen text wrapped in delimiters, `filterTouchesWhenObscured`. |
| **Offline capable** | Optional on-device LiteRT-LM brain; cloud keys are optional. |
| **Flavors** | `sideload` (full, screen control on), `voiceLite` (voice only, no accessibility) and `playStore` (policy-safe build). |

---

## Download

Get the APK you need from the **[Releases](https://github.com/sufiyan-sabeel/Teta-sky/releases/latest)** page:

| APK | ABIs | Use it for |
| --- | --- | --- |
| `teta-sky-sideload-arm64-v8a-release.apk` | `arm64-v8a` | Almost every modern Android phone (smallest download) |
| `teta-sky-sideload-armeabi-v7a-release.apk` | `armeabi-v7a` | Older 32-bit phones |
| `teta-sky-sideload-universal-release.apk` | `arm64-v8a` + `armeabi-v7a` + `x86` + `x86_64` | One file that installs on any phone or emulator |

**Install:** allow *Install unknown apps* for your browser / Files app, then open the APK.

> The release APKs are signed with the project's debug certificate unless `SKYDIVE_KEYSTORE_*` signing secrets are set. A differently signed build needs an uninstall before installing.

---

## Permissions

teta(∅)-sky asks only for what it uses, and everything can be granted individually:

| Permission | Why |
| --- | --- |
| **Screen Control** (Accessibility service) | Read the screen and perform taps / swipes / typing. |
| **Display over other apps** | Floating companion, HUD and visual guidance overlay. |
| **Microphone** | Voice input and live calls. |
| **Notifications** | Foreground service status and replies. |
| Contacts · Phone calls · SMS *(sideload flavor)* | Calling and messaging on your behalf, always with a confirmation step. |
| Notification access *(opt-in)* | Read and summarise notifications. |

Android 13–16 hides Accessibility behind **Restricted settings** for sideloaded apps: open *App info → ⋮ → Allow restricted settings* once, then enable **Screen Control**.

---

## Requirements

- Android **8.0 (API 26)** or newer, **Android 16 (API 36)** targeted.
- ~30 MB free storage.
- Optional: a Gemini / OpenRouter / Groq API key, or an on-device model, for the AI brain. Screen control, OCR, companions and automation work without any account.

---

## Tech stack

| Layer | What is used |
| --- | --- |
| Language | Kotlin 2.4 |
| UI | Jetpack Compose (BOM 2025.01.01), Material 3, Neo-Brutalist design tokens |
| Build | Gradle 8.10.2, Android Gradle Plugin 8.7.3, JDK 17 |
| Voice | Gemini Live WebSocket + HTTP SSE fallback, Android SpeechRecognizer / TTS |
| On-device AI | LiteRT-LM (`com.google.ai.edge.litertlm`), ML Kit OCR & subject segmentation |
| Data | SQLite (WAL), DataStore / SharedPreferences |
| Tooling | GitHub Actions (debug + release APK workflows) |

---

## Project structure

```
app/
├── src/main/java/ai/skydive/agent/
│   ├── brain/          # hybrid Jarvis brain, streaming, cross-script matching
│   ├── voice/          # live audio, TTS, speech pipeline
│   ├── accessibility/  # Screen Control service + screen reliability
│   ├── overlay/        # floating companion, HUD, visual ink
│   ├── automation/     # macros, routines, automation studio
│   ├── mcp/            # local MCP server (76 tools)
│   ├── capabilities/   # device, files, OCR, system settings
│   ├── security/       # safety floor, taint guard, secure prefs
│   ├── core/           # prefs, memory, policy, identity
│   ├── service/        # foreground services, quick tile, call actions
│   └── ui/             # Compose screens + Neo-Brutalist components
├── src/main/assets/    # 3D companion renders, fonts, briefing
└── src/sideload/       # sideload-only manifest + brain sources
.github/workflows/      # CI: debug APK + release APKs
docs/                   # logo and thumbnail
```

---

## Build

### GitHub Actions (recommended)

1. Fork or push the repository to GitHub.
2. Open **Actions**.
3. **Release teta(∅)-sky APKs (arm64, armv7, universal)** — builds the split release APKs and publishes them to a GitHub Release. It runs on a `v*` tag push or manually from **Run workflow**.
4. **Build teta(∅)-sky Android Debug APK** — runs on every push to `main` and uploads the debug APK as an artifact.

### Local build

```bash
# 1. Point Gradle at your Android SDK (or set ANDROID_HOME)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# 2. Build the split release APKs (arm64-v8a, armeabi-v7a, universal)
chmod +x gradlew
./gradlew assembleSideloadRelease --stacktrace --no-daemon
```

Output:

```
app/build/outputs/apk/sideload/release/teta-sky-sideload-arm64-v8a-release.apk
app/build/outputs/apk/sideload/release/teta-sky-sideload-armeabi-v7a-release.apk
app/build/outputs/apk/sideload/release/teta-sky-sideload-universal-release.apk
```

Other useful tasks: `assembleSideloadDebug`, `assembleVoiceLiteRelease`, `assemblePlayStoreRelease`, `testSideloadDebugUnitTest`.

To sign release builds with your own key, export `SKYDIVE_KEYSTORE_PATH`, `SKYDIVE_KEYSTORE_PASSWORD`, `SKYDIVE_KEY_ALIAS` and `SKYDIVE_KEY_PASSWORD` before running Gradle (or add them as repository secrets for CI).

---

## Releases & versioning

- Every release ships three APKs: `arm64-v8a`, `armeabi-v7a` and a universal APK.
- `v0.0.1` is the current release — the same APK files as the earlier `v4.6.3` build, republished under the new version scheme. The repo source reports `versionName 0.0.1`, `versionCode 70`.
- See [CHANGELOG.md](CHANGELOG.md) for the full history.

---

## Credits & license

- Designed and maintained by **Umaiz Sufiyan**.
- Based on the open-source `deepx-jarvis` codebase.
- Third-party libraries (Jetpack Compose, ML Kit, LiteRT-LM, kotlinx.serialization and others) remain under their own licenses.
- No license file has been added to this repository yet — please open an issue before redistributing.
