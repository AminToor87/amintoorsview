# AminToorView — XIAO ESP32-S3 Wi-Fi CSI Prototype

A mobile-first Wi-Fi sensing prototype for a Seeed XIAO ESP32-S3. The firmware exposes CSI sample data over a local HTTP endpoint so the companion AminToorView Android app can process it on the phone instead of depending on a laptop, Raspberry Pi, or cloud server at runtime.

> **Alpha / firmware-only release.** This draft contains two ESP32-S3 firmware binaries and setup documentation. The Android APK, Android app source, ESP32 firmware source, and reproducible build files were not present in the shared project artifacts and are not included. The source code is therefore not available in this release.

## What it is

The shared project describes this data path:

```text
XIAO ESP32-S3  --local Wi-Fi-->  AminToorView Android app
                                      └─ local signal processing
```

The companion app was described as calculating presence, movement score, CSI signal quality, RSSI, a signal trace, and experimental breathing/heart-rate estimates on the phone. Those app capabilities are reported in the project notes; the app itself is not included here.

This is a custom AminToorView HTTP integration, **not the official RuView UDP firmware**. The shared project also states that full RuView DensePose/pose processing is not embedded in the phone app. Do not treat this prototype as a medical device; breathing and heart-rate estimates are experimental and are not medical measurements.

## Hardware and firmware

- Target: ESP32-S3, specifically a board with 8 MB flash
- Flash mode: DIO
- Merged image size: 8,388,608 bytes
- Default device URL: `http://192.168.4.1`
- Firmware endpoint: `GET /api/csi/latest`

The merged image is intended to be flashed at address `0x0` on a compatible 8 MB ESP32-S3. Do not flash it to another chip or a board with a different flash size. See [Flashing and phone setup](docs/FLASHING.md).

## Connect the phone

After flashing and restarting the board, the project notes say the board creates a Wi-Fi access point:

- SSID: `AminToorView-ESP32`
- Default passphrase: `amintoorsview`

The default passphrase is embedded in this firmware and is disclosed here because it is needed to connect. Treat it as a public demo credential; use the board only in a controlled test setting until a build with a changeable, unique passphrase is available. Connect the phone to that network and set the device URL in AminToorView to `http://192.168.4.1`.

## Downloads and integrity

Planned release: [AminToorView v0.1.0-alpha.1](https://github.com/AminToor87/amintoorsview/releases/tag/v0.1.0-alpha.1). This link will only work if the proposed repository and release are approved and published.

| File | Intended use | Size | SHA-256 |
|---|---|---:|---|
| `AminToorView_XIAO_ESP32S3_8MB_merged.bin` | Complete image; flash at `0x0` | 8,388,608 bytes | `bcf6bad7581de685b1205041a23c08388b631f5913d90344f4576a6fe1ea1bad` |
| `AminToorView_XIAO_ESP32S3_8MB_app.bin` | Optional app-only image for a compatible existing flash layout; the correct standalone flash offset was not supplied | 896,832 bytes | `a7a927b671f3c2521370c83731b483d43e69751e05d9e7457e9d2e574fa5eec8` |

The hashes above were calculated from the recovered files. Verify downloads with `sha256sum` and compare them with [`SHA256SUMS.txt`](SHA256SUMS.txt). For normal first-time flashing, use the merged image only.

## Important limits

- The shared project artifacts contain firmware binaries, not source code, the Android APK, or a complete app project.
- The firmware was reported as compile/package complete, but no physical XIAO board runtime test is documented.
- The `/api/csi/latest` URL and sample JSON were described in the project notes; no live response from a physical board was captured during this review.
- The standard RuView firmware's usual UDP-to-backend flow is different from this custom direct-to-phone HTTP path.
- The app's full DensePose/pose functionality is not part of this release.
- No project-specific license was supplied. No license file is included in this draft, and reuse permissions should not be assumed.

## Project status

This is a transparent firmware-only preview of the shared project, not a source-code release. A full developer release would need the ESP32 source/build configuration and the Android source or installable APK, plus a confirmed project license and hardware test notes.
