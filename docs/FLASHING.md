# Flashing and phone setup

## Check compatibility first

This merged image is for an ESP32-S3 board with 8 MB flash and DIO flash mode. Do not flash it to an ESP32-C6, another chip, or a board with a different flash size. The project records no physical-board test, so the first use should be treated as an alpha test.

The firmware creates a local access point with a default passphrase (`amintoorsview`). That passphrase is public and embedded in this build. Use only in a controlled test setting; do not rely on it as a secure network credential.

## Flash the complete image

1. Download `AminToorView_XIAO_ESP32S3_8MB_merged.bin` from the release assets.
2. Verify its SHA-256 against `SHA256SUMS.txt`.
3. In a compatible ESP32 flasher, select chip **ESP32-S3**, set flash address **`0x0`**, and flash the merged image.
4. Restart or power-cycle the board.

The shared project specifies that the merged image should be flashed at `0x0`. The optional app-only image is not intended for first-time flashing; the required offset for that image was not documented.

## Connect AminToorView

1. On the phone, connect to Wi-Fi network `AminToorView-ESP32`.
2. Enter the default passphrase `amintoorsview`.
3. In AminToorView, set the device URL to `http://192.168.4.1`.
4. The app is expected to read `GET /api/csi/latest`.

The app APK is not included in this firmware-only draft. The endpoint and connection details come from the shared project notes; they have not been verified against a physical board in this review.

## If connection fails

- Confirm that the board is an ESP32-S3 with 8 MB flash and that the merged image was flashed at `0x0`.
- Confirm the phone is on the board's `AminToorView-ESP32` network.
- Try the documented URL `http://192.168.4.1/api/csi/latest` in a browser on the phone to check whether the endpoint responds.
- Record the exact board variant, flash result, and response before changing firmware or assuming RuView backend compatibility.
