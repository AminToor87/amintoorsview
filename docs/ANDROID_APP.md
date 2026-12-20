# AminToorView Android app

## Use it

The app is a single-screen Android dashboard for the AminToorView ESP32-S3 HTTP prototype. Join the board's `AminToorView-ESP32` access point in Android Wi-Fi settings, install the candidate APK, then connect to:

```text
http://192.168.4.1/api/csi/latest
```

The endpoint field can be changed for another local device. The app remembers the URL on that phone. Tap **Connect** to begin polling, or **Disconnect** to stop. Requests run every 250 ms after the prior request completes. The app does not join Wi-Fi itself.

For the **presence proxy**, first make sure the sensing area is empty and reasonably still, then tap **Calibrate empty room** and leave the area clear for 15 seconds. Calibration needs at least 20 valid frames. Once saved, the app compares later amplitude arrays with that phone-side baseline. Recalibrate after moving the board, changing the monitored room or materially changing the Wi-Fi setup. The baseline stays in memory only and is cleared on reconnect or app restart.

## First on-device baseline check

1. Install the candidate APK and connect the phone to the XIAO's Wi-Fi access point. Keep the board fixed in its intended location and open the app.
2. Tap **Connect** and wait until the app reports **DEVICE CONNECTED** and has received CSI frames.
3. Make the sensing area empty and still. Tap **Calibrate empty room**; keep people and moving objects out of the area for the full 15 seconds. The app needs at least 20 valid frames.
4. After the baseline is saved, walk through the same area for several seconds. Watch for the movement index and `POSSIBLE` state. `POSSIBLE` means only that the amplitude pattern changed from the baseline.
5. Leave the area empty again and wait for `NO CHANGE`. It means no strong change from the baseline, not proof that the room is empty.
6. If the app says `LOW DATA`, `UNKNOWN`, or `RECALIBRATE`, check the endpoint and array format, then reconnect and calibrate again. Repeat after moving the board or changing the room/Wi-Fi setup.

For an accuracy check, repeat the walk-in/leave sequence several times and also note any `POSSIBLE` events when nobody is present. A second test with a stationary person is useful because an amplitude-only system may not distinguish a still person from the empty-room baseline. This is a prototype test, not a safety or occupancy test.

## Response format

The parser accepts a JSON object at the response root or under a top-level `data` object. `amplitudes` is required and must be a non-empty numeric array. `rssi`, `sample_rate`, and `timestamp` are optional.

```json
{
  "amplitudes": [12.4, 13.1, 11.8, 14.2],
  "rssi": -48,
  "sample_rate": 20,
  "timestamp": "2026-12-16T10:00:00Z"
}
```

This is an illustrative shape from project notes, not a live capture. Firmware source, API documentation, and a real board response were not supplied, so field meaning, array ordering, and sampling behavior still need hardware verification.

## What the values mean

This app is a local signal-change prototype, not an exact or validated human detector:

- **Presence proxy:** after empty-room calibration, the app estimates a per-index median and median-absolute-deviation scale for the amplitude values. A later frame is flagged as `POSSIBLE` only after three consecutive frames exceed the calibration-derived anomaly threshold; it clears after ten consecutive frames fall below it. `POSSIBLE` means the CSI amplitude pattern differs from that baseline. It does **not** mean a human has been confirmed. Furniture movement, the device, radio conditions, interference, or other moving objects can also change the pattern; a stationary person may be missed.
- **Movement:** a smoothed 0–100 relative signal-change index from consecutive amplitude arrays. It is not speed, distance, number of people, or a calibrated movement magnitude. Before calibration, it is marked uncalibrated.
- **Unknown / low data:** shown before calibration, when the amplitude layout changes, when too few values are valid, or after repeated request failures. The app clears the displayed movement score after three consecutive failed polls rather than leaving a stale score on screen.
- **CSI quality:** a frame-completeness proxy based on the valid-amplitude count (up to 64) and optional `sample_rate` (up to 20 samples/second). It is not SNR or link quality.
- **RSSI:** displayed in dBm when supplied, as diagnostic context only; it is not treated as proof of presence or movement.
- **Signal trace:** a rolling series of the mean amplitude per HTTP response. If `/latest` repeatedly returns an old frame, the current optional timestamp/sequence information is not sufficient to reliably distinguish every repeated snapshot.
- **Breathing and heart rate:** experimental frequency estimates from the history of frame-mean values. They are not medical measurements and must not be used for health decisions.

Espressif's [ESP-CSI overview](https://docs.espressif.com/projects/esp-techpedia/en/latest/esp-friends/solution-introduction/esp-csi/esp-csi-solution.html) describes richer CSI information such as amplitude, phase, and subcarrier-level channel data; its [ESP-CSI project](https://github.com/espressif/esp-csi) includes a dedicated motion/presence demo with on-site training. The API shape available to this app documents only a numeric amplitude array and optional metadata. It does not expose verified phase data, packet IDs, labels, or validated timing semantics. The phone-side calibration is therefore a basic environment-specific change detector, not a substitute for Espressif's sensing pipeline or real-world validation.

## Privacy and network permissions

The app uses only Android's `INTERNET` permission to request the configured endpoint. It has no account, ads, analytics, third-party SDK, cloud API, or data-upload path. It does not request network-state, location, microphone, camera, contacts, or storage permissions. Calibration frames and signal summaries stay in memory and are not persisted.

The default endpoint uses plain HTTP because the firmware address does not provide HTTPS. Use only on a trusted local test network. The APK permits cleartext traffic for the prototype endpoint.

## Build metadata

- Application ID: `com.amintoor.amintoorsview`
- Version: `0.1.0-alpha.2` (`versionCode` 2)
- Minimum Android: 6.0 / API 23
- Target Android: API 36 (Android 16); compile SDK: API 36
- Dependencies: Android platform only; no third-party libraries
- Source build: `cd android-app && ./gradlew assembleRelease` (unsigned unless a local signing key is configured)

The candidate APK is signed with a dedicated app key stored outside this repository. Preserve that key and its passwords so future APK updates remain installable over this one. Signing material is not included in the repository or release assets.
