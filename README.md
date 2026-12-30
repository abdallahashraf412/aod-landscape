# AOD Landscape

A lightweight Android Always-On Display (AOD) app designed specifically for **landscape mode**, featuring quick on/off switches everywhere.

## Download

Download the latest signed APK directly: **[aod-landscape.apk (v1.2.0)](https://github.com/abdallahashraf412/aod-landscape/raw/v1.2.0/release/aod-landscape.apk)**

Or browse [Releases](https://github.com/abdallahashraf412/aod-landscape/releases) and [`release/aod-landscape.apk`](release/aod-landscape.apk).

- **Package:** `com.aod.landscape`
- **Version:** `1.2.0`
- **Minimum Android:** 8.0 (API 26)
- **Target Android:** 15 (API 35)
- **Size:** ~291 KB

## Clock Styles (11 Total)

Pick styles from the live **2-column visual picker** in the main app, or tap the **palette icon** inside the AOD floating control bar to cycle through them anytime:

- **Futuristic Wide Metallic:** Cyber Blue, Ember Orange, Chrome Silver (`Michroma` + metallic gradients)
- **Brush Italic Script:** Sunset Script, Electric Script, Neon Lime (`Kaushan Script` + vibrant gradients)
- **Geometric Bauhaus Blocks:** Coral Amber, Mint Cyan, Violet Slate (custom vector block digits `0–9` with duotone gradients)
- **Combination:** Analog Combo (minimal 60-tick dial with emerald second hand + dynamic greeting + `Oswald` condensed digital time)
- **Minimal:** Classic Minimal (thin typography with customizable accent colors)

## Ways to Open / Close AOD

1. **Main App Switch** — Toggle **Enable AOD Landscape** on or off to arm automatic landscape AOD when your screen turns off, or tap **Open AOD Landscape Now**.
2. **In-AOD Switch** — Tap anywhere on the clock screen to reveal the floating control pill with an **AOD on/off switch**, brightness slider, **style switcher**, orientation button, settings shortcut, and close (`X`) button. Double-tap to close immediately.
3. **Quick Settings Tile** — Add **AOD Landscape** to your Android Quick Settings shade to toggle it on or off from anywhere.
4. **Notification Actions** — Silent foreground notification with **Open AOD** and **Turn Off** buttons.

## Features

- **Only when phone is landscape** — Optional accelerometer trigger that opens AOD only when the phone is placed horizontally (with a 10-second dock grace window on screen-off/charger plug-in, plus auto-close if held upright in portrait)
- **Runs in background even when app is closed** — `stopWithTask="false"` foreground service + automatic `AlarmManager` restart via `RestartReceiver` if swiped away from Recents + **Unrestricted battery** setup row
- True `#000000` OLED black fullscreen landscape display (`Auto`, `Left`, `Right`)
- Lock screen display support (`setShowWhenLocked` / `setTurnScreenOn`) and edge-to-edge cutout support
- OLED burn-in protection (gentle minute-by-minute position shift)
- 12-hour / 24-hour clock, optional seconds, day & date, battery indicator with charging state
- 6 accent colors (for Classic Minimal), brightness dimming down to 5% (with software dim veil below 30%)
- **Only while charging** option (StandBy / bedside clock mode)
- Automatic restore after reboot (`BOOT_COMPLETED`, `QUICKBOOT_POWERON`, app update)

## Permissions

- **Display over other apps** *(optional, recommended on Android 10+)* — Instant auto-open when screen locks (falls back to a full-screen notification trigger otherwise).
- **Notifications** *(Android 13+)* — Shows the silent Open / Turn Off switch notification.
- **Keep running when closed** *(Battery optimization exemption)* — Prevents Android and OEM battery savers from stopping the background service when the app is closed.

## Building from Source

Requires JDK 11+ and Android SDK (`build-tools;35.0.0`, `platforms;android-35`).

```bash
chmod +x build.sh
./build.sh
```

Output: `build/aod-landscape.apk`
