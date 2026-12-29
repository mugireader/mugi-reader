# Testing on Android

Agents drive a phone or emulator through [mobile-mcp](https://github.com/mobile-next/mobile-mcp) (Apache-2.0, npm `@mobilenext/mobile-mcp`). The server is configured in `.kiro/settings/mcp.json`. It needs `adb` (Android platform-tools) and `ANDROID_HOME=/home/berni/Android/Sdk`.

## 1. Test targets

| Target | Use | Notes |
| --- | --- | --- |
| Owner's phone: Xiaomi Redmi Note 13 Pro, Android 16 (BP2A250605031.83), HyperOS 3.0.308.0 | Performance checks: NFR-01 (1080p HEVC/H.264 playback) and NFR-02 (tap to popup under 300 ms). See `docs/specs/001-player-and-scanning/requirements.md`. | Model string to be confirmed with `adb shell getprop ro.product.model`. USB or wireless debugging. |
| Emulator AVD `mugi-test` (Android 16, API 36, x86_64) | Repeatable functional checks. | Lives in `~/.config/.android/avd` (set `ANDROID_AVD_HOME`). Start it with `$ANDROID_HOME/emulator/emulator -avd mugi-test`. Emulator video decoding says nothing about NFR-01 or NFR-02. |

## 2. Phone setup

HyperOS 3 specifics are not confirmed from a source. Use these general steps and check the phone's own menus.

1. Settings > About phone, tap the OS version 7 times to enable Developer options.
2. Settings > Additional settings > Developer options: enable **USB debugging**.
3. On Xiaomi phones also enable **USB debugging (Security settings)** and **Install via USB**. Both may ask you to sign in to a Mi account.
4. Connect by USB, accept the "Allow USB debugging" prompt, then run `adb devices`. The phone must show as `device`, not `unauthorized`.

Wireless debugging (Android 11+):

1. Enable **Wireless debugging** in Developer options (phone and computer on the same network).
2. Choose "Pair device with pairing code". Run `adb pair <ip>:<pairing-port>` and enter the code.
3. Run `adb connect <ip>:<port>` using the port shown on the Wireless debugging screen (it differs from the pairing port).
4. Confirm with `adb devices`.

## 3. How agents use mobile-mcp

Typical flow:

1. `mobile_list_available_devices`: pick the target. Ask which one if both are attached.
2. `mobile_install_app` with the debug APK, then `mobile_launch_app` with the package name.
3. `mobile_list_elements_on_screen` (accessibility snapshot) and `mobile_take_screenshot` to see the state.
4. `mobile_click_on_screen_at_coordinates`, `mobile_double_tap_on_screen`, `mobile_long_press_on_screen_at_coordinates`, `mobile_swipe_on_screen`, `mobile_drag_on_screen` to interact. `mobile_type_keys` and `mobile_press_button` for input.
5. `mobile_get_device_logs` (logcat) and `mobile_list_crashes` when something fails.
6. `mobile_terminate_app`, `mobile_clear_app_data` or `mobile_uninstall_app` to reset.

Rule: every test or check names the requirement it verifies (for example `FR-05 ...`, `NFR-02 ...`), in the test name or the report.

## 4. Layers

- **Unit tests (JVM):** cue and subtitle logic. Fast, no device.
- **Instrumented and Compose tests:** UI components and app wiring, run on the emulator.
- **Agent-driven mobile-mcp checks:** gestures and scan flows end to end, plus performance checks on the owner's phone.

## 4a. Commands

Environment (not in non-interactive shells by default):

```sh
export JAVA_HOME="$(mise where java@temurin-21)" ANDROID_HOME="$HOME/Android/Sdk" ANDROID_AVD_HOME="$HOME/.config/.android/avd"
```

| Command | Runs | Needs |
| --- | --- | --- |
| `python3 tools/fixtures/build_fixtures.py` | Builds the fixture dictionaries, `cues.mkv`, `multi.mkv`, `plain.mp4` and the external SRTs into `tools/fixtures/out/` (deterministic). Run it once after cloning. | ffmpeg |
| `./gradlew testDebugUnitTest` | JVM unit tests: cue text, lookup text, tap zones, gestures, cue index (mpv `sub-seek` semantics), SRT/ASS/VTT parsing, Matroska reader on fixtures, glossary HTML, popup, timing, BR-01 | fixtures |
| `./gradlew connectedDebugAndroidTest` | On the emulator or phone: real hoshidicts import and lookup (Japanese deinflection, Chinese), and end-to-end player flows with real libmpv: tap zones, swipes, dead band, scan, pause on scan, track switch to Chinese, offset, resume | a booted device, fixtures |
| `MUGI_REAL_MKV=<file.mkv> MUGI_REAL_EXPECT=<expect.txt> ./gradlew testDebugUnitTest --tests '*MatroskaRealFileTest*'` | Cross-checks the Matroska reader against ffprobe on a real episode. Make the expect file with `tools/fixtures/expect_from_ffmpeg.py <file.mkv>`. | a real MKV |

Start the emulator headless: `$ANDROID_HOME/emulator/emulator -avd mugi-test -no-window -no-audio -gpu swiftshader_indirect -no-snapshot-save`.

Instrumented tests start the player with the debug extras `app.mugi.reader.START_AT` (seconds) and `app.mugi.reader.START_PAUSED` (boolean) so cue positions are exact.

## 5. Safety

- Agents must not read or change the owner's phone data, accounts, other apps or settings.
- Only install, launch, clear and uninstall the debug build `app.mugi.reader.debug` (release build: `app.mugi.reader`).
- Do not use `mobile_open_url`, `mobile_set_location` or `mobile_clipboard` on the owner's phone unless a test needs it and the owner agreed.
- Prefer the emulator unless the check needs the real phone.
