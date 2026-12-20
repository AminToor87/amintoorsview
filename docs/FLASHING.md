# Flashing and phone setup

## Check compatibility first

The existing merged image is for an ESP32-S3 board with 8 MB flash and DIO flash mode. Do not flash it to an ESP32-C6, another chip, or a board with a different flash size. No physical XIAO board test is documented, so first use is an alpha test.

The firmware creates a local access point using a public default passphrase (`amintoorsview`) embedded in this build. Use only in a controlled test setting; do not rely on it as a secure network credential.

## Flash the complete image

1. Download `AminToorView_XIAO_ESP32S3_8MB_merged.bin` from the [v0.1.0-alpha.1 firmware release](https://github.com/AminToor87/amintoorsview/releases/tag/v0.1.0-alpha.1).
2. Verify its SHA-256 against that release's `SHA256SUMS.txt`.
3. In a compatible ESP32 flasher, select chip **ESP32-S3**, set flash address **`0x0`**, and flash the merged image.
4. Restart or power-cycle the board.

The project specifies that the merged image should be flashed at `0x0`. The optional app-only image is not intended for first-time flashing; its standalone offset was not documented.

## Connect and install AminToorView

1. In Android Wi-Fi settings, join `AminToorView-ESP32` and enter the firmware's default passphrase shown above.
2. Download and install `AminToorView-android-v0.1.0-alpha.2.apk` from the proposed app prerelease. The APK targets Android 6.0 (API 23) or newer. Android may ask you to allow installation from the app that opened the file.
3. Open AminToorView. The default endpoint is `http://192.168.4.1/api/csi/latest`.
4. Tap **Connect**. The app polls the endpoint over the local network and renders frame metrics and a rolling signal trace.

The candidate APK has been built and signed. The app can parse the documented response shape, but its connection with a physical board and the endpoint contract remain unverified because no live device response was available.

## If connection fails

- Confirm that the board is an ESP32-S3 with 8 MB flash and that the merged image was flashed at `0x0`.
- Confirm that the phone is connected to `AminToorView-ESP32`; some Android versions show “no internet” for this access point. Stay connected to the device network for the local endpoint test.
- In AminToorView, confirm the endpoint is `http://192.168.4.1/api/csi/latest`.
- Try that URL in the phone browser to see whether the endpoint responds.
- The app requires a numeric `amplitudes` array at the JSON root or inside `data`. `rssi`, `sample_rate`, and `timestamp` are optional.
- Record the exact board variant, flash result, and response before changing firmware or assuming RuView backend compatibility.
