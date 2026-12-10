# Siddu Remote

A fully offline infrared remote for Sharp TVs, built for phones with a physical IR blaster. It has a polished Compose app and a home-screen widget that transmits IR directly, without opening the app.

- Package: `com.siddu.remote` · Min Android 9 (API 28) · Target/compile SDK 37
- No INTERNET permission, no ads, no analytics, no account. The only permission is `TRANSMIT_IR`.
- Light theme only.

> **Physical compatibility is not verified.** The built-in codes come from public community databases. Sharp does not use one universal code set, and nothing here has been tested against a real TV yet. See [Physical TV testing](#physical-tv-testing-procedure).

## Features

- 13 buttons only: Power, Volume +/-, Menu, Settings, Source, Back, OK, Play/Pause, Up/Down/Left/Right. OK and Play/Pause are separate; Menu and Settings are separate.
- Circular D-pad with a prominent OK key, large power key, one-handed layout, haptic ticks, hold-to-repeat on volume and direction keys.
- Honest status: shows IR hardware availability and the result of the last transmit. It never shows "TV connected", because IR is one-way.
- Home-screen widget with all 13 buttons.
- Settings: hardware detection, supported carrier ranges, profile selection, IR test/calibration, widget instructions, version, about.
- IR test screen: send any button's current mapping, type any protocol/address/command, step through commands one at a time to find unknown keys, and save the result as an override that the app **and widget** both use.

## Architecture

```
app/src/main/java/com/siddu/remote/
  ir/               IrTransmitter interface, ConsumerIrTransmitter (real), MockIrTransmitter (tests),
                    FrequencyValidator
  ir/protocol/      NecEncoder, SharpEncoder, IrCode types, CodeParser, IrCodeSerializer
  ir/profiles/      IrProfile + SharpProfiles (built-in code sets with source evidence)
  remote/           RemoteCommand, CommandRegistry, RemoteController (send, debounce, error mapping)
  data/             SettingsRepository (SharedPreferences) + in-memory test double
  widget/           RemoteWidgetProvider (RemoteViews), WidgetButtons
  ui/               RemoteViewModel, RemoteApp, screens/, components/, theme/
  utils/            Hex
```

MVVM with a repository for settings. `RemoteController` is the single send path shared by the UI and the widget. It runs every transmit on one background thread (so taps are sent in order and the main thread never blocks), drops identical presses within 60 ms, and maps every outcome (sent, unmapped, no hardware, bad frequency, driver failure) to a typed result.

### Why RemoteViews, not Glance

The widget uses plain `RemoteViews` with an XML layout. Glance renders to RemoteViews anyway, adds a dependency and startup cost, and gives no benefit for a static grid of buttons. RemoteViews behaves identically from API 28 up and keeps the APK small. No lock-screen widget is provided or investigated, by design.

### Widget design

- Each button has its own immutable broadcast `PendingIntent` targeting `RemoteWidgetProvider` by explicit component, so a tap can never start an activity.
- The receiver uses `goAsync()` so the process stays alive until the background transmit finishes.
- No service, no boot receiver, no periodic updates (`updatePeriodMillis=0`). After a reboot or process death the launcher requests fresh views and the buttons work again; the dependency graph is rebuilt lazily from the `Application`.
- Weighted layout: buttons grow with the widget and resize horizontally and vertically.
- Problems (unmapped button, no hardware) show a short toast. Success is silent.

## IR hardware requirements

The phone needs an IR emitter (`ConsumerIrManager.hasIrEmitter()`). Both supported protocols use a 38 kHz carrier. The app reads the phone's supported carrier ranges and validates against them: a frequency slightly outside a range (within 10%) is moved to the nearest supported edge, and anything further is rejected rather than sent wrong. If no emitter exists, the app installs fine and reports that clearly.

## Sharp IR profiles

| Profile | Protocol | Source | Mapped buttons |
|---|---|---|---|
| **Sharp Aquos (NEC Extended)** (default) | NEC Extended, address `0x007F` | Flipper-IRDB `Aquos.ir`, `Sharp_Aquos_32BG3E.ir` | Power, Vol +/-, Menu, Source, Back*, OK, arrows |
| Sharp legacy (15-bit) | Sharp, address 1 | IRDB `Sharp/TV/LC-20SH1E` | Power, Vol +/-, Menu, Source |
| Sharp Roku TV (NEC) | NEC, address `0x04` | Flipper-IRDB `Sharp_Roku_TV.ir` | Power, Vol +/-, Back, OK, arrows, Play/Pause |
| Custom | any | you | nothing pre-filled |

\* Back uses the set's Exit key, the closest published match.

**Unmapped on purpose:** no public code was found for Settings or Play/Pause on the Aquos set, Back/arrows/OK/Settings/Play-Pause on the legacy set, or Menu/Settings/Source on Roku. These are left empty instead of guessed. Pressing one shows a message; assign a code on the IR test screen.

Protocol timings follow the Linux kernel's `ir-nec-decoder` and `ir-sharp-decoder` constants.

## Home-screen widget setup

1. Touch and hold an empty spot on the home screen, choose **Widgets**, find **Siddu Remote**.
2. Drag it onto the home screen and resize if desired.
3. Tap any button; it transmits directly.

## Building locally

Requires JDK 17+ and the Android SDK (platform 37, build tools 36).

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # unsigned unless signing variables are set
```

### Signing a release locally

No key material is ever committed. Provide these environment variables and the release build is signed:

```bash
export SIDDU_KEYSTORE_PATH=/path/to/release.jks
export SIDDU_KEYSTORE_PASSWORD=...
export SIDDU_KEY_ALIAS=...
export SIDDU_KEY_PASSWORD=...
./gradlew assembleRelease
```

To sign an existing unsigned APK instead: `apksigner sign --ks release.jks --out siddu-remote.apk app-release-unsigned.apk`.

In CI, add the repository secrets `SIDDU_KEYSTORE_BASE64` (base64 of the keystore), `SIDDU_KEYSTORE_PASSWORD`, `SIDDU_KEY_ALIAS`, `SIDDU_KEY_PASSWORD`. Without them CI produces an unsigned release APK.

## Running tests

```bash
./gradlew testDebugUnitTest              # JVM unit tests
./gradlew lintDebug                      # Android lint
./gradlew connectedDebugAndroidTest      # needs an emulator or device
bash scripts/check_permissions.sh app/build/outputs/apk/debug/app-debug.apk
```

Unit tests cover protocol encoding, the command registry and profiles, frequency validation, input parsing, controller debouncing/ordering/error handling, and widget button mapping. Instrumentation tests cover IR hardware present/absent/invalid-frequency (via `MockIrTransmitter`), widget PendingIntents (broadcast, never activity), every widget button transmitting through the receiver, rapid taps, process recreation, settings persistence, and activity lifecycle. Tests use a mock transmitter, so no IR hardware is needed.

## Downloading APK artifacts

Open the repository's **Actions** tab, pick a run of **Android CI**, and download `siddu-remote-debug-apk` or `siddu-remote-release-apk` from the Artifacts section.

## Physical TV testing procedure

1. Install the debug APK on the phone. Aim the phone's IR window (usually the top edge) at the TV from 1 to 2 m, away from direct sunlight.
2. Open **Setup**, confirm IR hardware shows *Detected*.
3. Try **Power** from the main screen with the default profile.
4. If the TV does not react, switch profile under **Setup** and retry. Test each of the other buttons too.
5. For buttons that do nothing or are unmapped, open **IR test**, pick the button, and use **Prev/Next** to step through commands under the right protocol/address until the TV reacts. **Save** it.
6. Verify the same buttons from the home-screen widget with the app closed.
7. Record which profile and overrides work.

## Known limitations

- IR is one-way: the app cannot tell whether the TV received anything.
- Physical compatibility is unverified. Built-in codes are community-sourced.
- Settings and Play/Pause have no published Aquos code; they need calibration.
- Some phones restrict IR use by vendor; whether the OnePlus Nord 6 behaves normally is untested.
- The widget cannot show state; it is a static button grid.
- Hold-to-repeat exists in the app only. The widget sends one command per tap.

## Fire TV remote, two widgets, scanner (update)

- **Fire TV remote** (second mode in the app, switch at the top): a Fire TV Stick has no IR receiver, so it is controlled over your home Wi-Fi with ADB (port 5555). Enable *Developer options → ADB debugging* on the Fire TV, enter its IP under Settings → Fire TV remote, tap **Save and test**, and choose *Always allow* on the TV once.
- **Customizable**: show/hide and reorder buttons, and add app hotkeys (YouTube, Netflix, Prime Video, Hotstar presets, or any installed app picked from the list). The Hotstar package name is a best guess; pick the real one from the installed-app list if the preset does not open it.
- **Two home-screen widgets**: *Siddu TV Remote* (IR) and *Siddu Fire TV Remote* (follows your Fire TV layout). Both send without opening the app.
- **Volume** is now a vertical +/- pill beside Power.
- **IR scanner** (Settings → IR test): pick a command and use *Auto-scan* to step through codes 1 every 1.5 s; stop when the TV reacts, then *Save as* the button. Use it to find Menu/Settings/OK/Back on your TV.
- Default profile is *Sharp legacy 15-bit* (Power, Volume, Source confirmed on the owner's TV; Menu/Settings/OK/Back not yet found).

### Permissions and privacy
`TRANSMIT_IR` (IR blaster), `INTERNET` and `ACCESS_LOCAL_NETWORK` (Android 17 prompt) are used only to talk to the Fire TV on your local network. No cloud, ads, analytics or accounts. CI fails if any other permission appears.

### Installing updates
CI debug APKs are signed with a fresh key each run, so uninstall the previous build before installing a new one.

### Verification status
Fire TV control and the new widgets are unit/instrumentation-tested with mocks only; neither IR nor ADB behavior has been verified on physical hardware beyond the owner's report above.

### Fire TV update
- Key presses now go through one persistent ADB shell and return immediately (the Fire Stick's `input` command is slow to start, so commands overlap instead of queueing).
- Fire screens, widget and buttons use Fire orange; the Sharp remote keeps its indigo theme.
- Optional **Swipe pad** (Customize → Swipe pad): swipe to move, tap for OK. Off by default; the D-pad stays on. Widgets show only the D-pad.
- **Settings** replaces Menu by default (opens Fire TV settings; Menu is still available in Customize). Volume, Mute, Rewind and Fast-forward are off by default; the Netflix hotkey was removed.
- YouTube and Hotstar hotkeys use red and navy fills with plain text labels (no logos).
- The saved layout was reset once so the new defaults apply.

### Fire TV pairing (no ADB)
Like the Amazon Fire TV app, the phone can pair with the Fire TV using a 4-digit PIN shown on the TV (Settings → Fire TV remote → Find my Fire TV → Show PIN → Pair). Navigation, Home, Back, Menu, Play/Pause, Rewind/Fast-forward and app launches then use the Fire TV's own remote service over HTTPS on your Wi-Fi. It is an unofficial, reverse-engineered protocol; the TV's certificate is self-signed, so certificates are not checked for connections to your Fire TV. Power, Volume, Mute, Sleep, Wake, Settings and typing still need the optional ADB setup.
