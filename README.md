# AminToorView — XIAO ESP32-S3 Wi-Fi CSI Prototype

AminToorView is a local Wi-Fi sensing prototype: a Seeed XIAO ESP32-S3 serves CSI samples over HTTP, and the Android companion app processes and displays them on the phone.

> **Candidate release `v0.1.0-alpha.2` — revised owner review.** This adds a calibrated signal-change proxy to the first Android app candidate. It is an experimental prototype, not exact human detection, a validated occupancy system, or a medical device. It is not the official RuView UDP/backend client.

## What is included

- `android-app/` — native Java Android app and Gradle project.
- `docs/ANDROID_APP.md` — setup, endpoint shape, calibration, local processing, privacy, and known limits.
- `docs/ARCHITECTURE.md` — data path and the calibrated signal-change estimator.
- `docs/FLASHING.md` — firmware and phone setup.
- `docs/RELEASE_NOTES_v0.1.0-alpha.2.md` — current candidate release notes.
- `release-assets/SHA256SUMS.txt` — integrity checksum for the proposed APK asset.
- `AminToorView-android-v0.1.0-alpha.2.apk` — proposed GitHub prerelease asset (attached to the release, not stored in Git history).

The earlier firmware prerelease remains at [v0.1.0-alpha.1](https://github.com/AminToor87/amintoorsview/releases/tag/v0.1.0-alpha.1); its firmware binaries are not duplicated in this app candidate.

## App dashboard

The app polls `GET http://192.168.4.1/api/csi/latest` and displays:

- A **presence proxy** comparing incoming amplitude arrays with a 15-second empty-room baseline; `POSSIBLE` means a sustained CSI pattern change, not confirmed human presence.
- A smoothed **relative movement index** from recent amplitude changes, plus a **CSI frame-completeness proxy**.
- Device-reported **RSSI**, when present, and a rolling **signal trace**.
- Experimental breathing and heart-rate estimates, which are not medical measurements.

For calibration, connect to the ESP32, make the sensing area empty and relatively still, then tap **Calibrate empty room** for 15 seconds. The app requires at least 20 valid frames. Recalibrate after changing the board position or materially changing the environment or Wi-Fi setup. Baselines are kept in memory only.

## Important accuracy limits

This endpoint is documented only as a numeric `amplitudes` array with optional RSSI, sample rate, and timestamp; the example schema has not been captured from a real XIAO. It does not provide verified packet identity, phase, or stable sample timing. People, pets, furniture, the sensor itself, multipath, interference, and Wi-Fi changes can all affect amplitudes. A stationary person may be missed; a non-human change may be flagged. `NO CHANGE` does not mean “room empty,” and `POSSIBLE` is not a probability or a reliable person count. Live-board calibration and labeled testing are required before making stronger claims.

Espressif's [ESP-CSI overview](https://docs.espressif.com/projects/esp-techpedia/en/latest/esp-friends/solution-introduction/esp-csi/esp-csi-solution.html) describes richer channel information and dedicated sensing components; its [ESP-CSI repository](https://github.com/espressif/esp-csi) includes a motion/presence demo with on-site training. The phone app uses a much simpler amplitude-only heuristic.

## Quick start

1. Flash the 8 MB ESP32-S3 firmware as described in [Flashing and phone setup](docs/FLASHING.md). Hardware restrictions and earlier firmware files are in [alpha.1](https://github.com/AminToor87/amintoorsview/releases/tag/v0.1.0-alpha.1).
2. Connect the phone to the board's `AminToorView-ESP32` Wi-Fi network. Its firmware uses a public default passphrase; use only in a controlled test setting.
3. Install the APK attached to the proposed `v0.1.0-alpha.2` prerelease. Android may ask permission to install from the app used to open the APK.
4. Open AminToorView, keep the default endpoint `http://192.168.4.1/api/csi/latest`, and tap **Connect**.
5. With the sensing area empty, tap **Calibrate empty room** and leave the area clear for 15 seconds. Then monitor the signal-change proxy; do not interpret it as exact human detection.

The app requires Android 6.0 (API 23) or newer and targets Android 16 (API 36). Enter another local URL before connecting if the endpoint differs.

## Expected endpoint response

The app accepts the response at the JSON root or inside a top-level `data` object. Only `amplitudes` is required.

```json
{
  "amplitudes": [12.4, 13.1, 11.8, 14.2],
  "rssi": -48,
  "sample_rate": 20,
  "timestamp": "2026-12-16T10:00:00Z"
}
```

This is an **illustrative schema**, not a captured response from a live board. The shared project does not include ESP32 firmware source or a physical-board test; see [protocol and app notes](docs/ANDROID_APP.md).

## Local processing and privacy

The app has no account, analytics, advertising, cloud processing, or third-party SDK. It requests Android's `INTERNET` permission only for the configured HTTP request. It does not request location, microphone, camera, contacts, or network-state permissions. Calibration frames and signal summaries are processed in memory and are not saved. The app does not join the ESP32 Wi-Fi network; connect through Android settings first.

Because the prototype endpoint uses plain HTTP, use it only on a trusted local test network. The firmware's default access-point password is public and embedded in its existing image.

## Build from source

Open `android-app/` in Android Studio with Android SDK Platform 36 installed, or run:

```bash
cd android-app
./gradlew assembleRelease
```

This produces an unsigned APK unless a local signing key is configured. The candidate APK is signed with a dedicated AminToorView key stored outside the repository; preserve it to sign future updates. No project license was provided, so no `LICENSE` file is included and reuse permissions should not be assumed.

## Project limits

- The existing firmware image targets an ESP32-S3 board with 8 MB flash and DIO mode; it is not for ESP32-C6 or other flash layouts.
- The API example is illustrative; live endpoint compatibility and the classifier have not been tested on a physical board.
- Emulator launch was unavailable in the build environment because hardware virtualization (`/dev/kvm`) is missing.
- Outputs are environment-specific signal heuristics, not validated presence detection, occupancy, identity, location, or person counts.
- Full RuView DensePose/pose processing is not included; the repository does not include firmware source/build configuration.
