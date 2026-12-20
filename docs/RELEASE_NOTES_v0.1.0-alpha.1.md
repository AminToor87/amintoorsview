# AminToorView v0.1.0-alpha.1 — XIAO ESP32-S3 Firmware

First proposed public alpha of the AminToorView direct-to-phone sensing prototype. This is a **firmware-only** drop for a compatible 8 MB ESP32-S3 board.

## Included assets

- `AminToorView_XIAO_ESP32S3_8MB_merged.bin` — complete 8 MB merged image; flash at `0x0`.
- `AminToorView_XIAO_ESP32S3_8MB_app.bin` — optional app-only image for a compatible existing flash layout. No standalone offset was supplied; do not use it for a first-time flash.
- `SHA256SUMS.txt` — checksums for both binaries.

## Intended workflow

The board exposes CSI sample data over local HTTP at `http://192.168.4.1/api/csi/latest`. The AminToorView Android app is intended to process those samples on the phone. After flashing, connect to Wi-Fi SSID `AminToorView-ESP32`; the passphrase in this build is `amintoorsview`.

## Verification and limitations

- Recovered merged image: 8,388,608 bytes; SHA-256 matches the value recorded in the project discussion.
- Recovered app-only image: 896,832 bytes; SHA-256 calculated during review.
- The original project discussion reports that the firmware image checksum was valid.
- No connected XIAO board/runtime test is documented.
- The Android APK and app source, ESP32 source, build scripts, partition configuration, and reproducible build instructions were not present in the shared project artifacts.
- This is custom AminToorView HTTP firmware, not official RuView UDP firmware. Full RuView DensePose/pose processing is not included in the app according to the project notes.
- Breathing/heart-rate features described for the app are experimental and not medical measurements.
- The default Wi-Fi passphrase is public and embedded in this build; use only in a controlled test environment.
- No project-specific license was supplied, so this draft does not assign a license.
