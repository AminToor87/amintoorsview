# AminToorView v0.1.0-alpha.2 — Android companion preview

This is the revised, unpublished owner-review candidate for the Android companion. It adds an empty-room calibration step and a smoothed, thresholded CSI amplitude-change proxy. No GitHub upload or release publication has occurred.

## Proposed APK assets

- `AminToorView-android-v0.1.0-alpha.2.apk` — signed Android companion APK; 33,527 bytes; SHA-256 `db3ed5b325697a0e970e8e2ad776b41f119b7cd24f37d4e28a11787182bc301d`.
- `SHA256SUMS.txt` — portable SHA-256 checksum manifest.

The APK uses application ID `com.amintoor.amintoorsview`, version code `2`, version name `0.1.0-alpha.2`, minimum Android API 23, target API 36 (Android 16), and compile SDK 36. It requests only `android.permission.INTERNET`. It is zip-aligned and signature-verified with APK Signature Schemes v1, v2, and v3. The AminToorView signing key remains outside the repository.

## Updated movement and presence proxy

- The operator can capture an empty-room baseline for 15 seconds; at least 20 valid amplitude frames are needed.
- The phone computes per-index medians and MAD-based scales from that baseline, then applies an adaptive threshold and consecutive-frame hysteresis.
- `POSSIBLE` now means the incoming CSI amplitude pattern differs persistently from the calibrated baseline. It does not confirm a person. `NO CHANGE` does not mean the room is empty.
- The movement tile is a smoothed relative signal-change index from 0 to 100, not speed or distance. Insufficient data and repeated endpoint failures result in unknown/cleared values.
- Calibration frames stay in memory; the baseline is reset when connecting again or restarting the app.

## Validation and limitations

`assembleRelease` and `lintRelease` completed successfully; lint reports no issues. A local synthetic estimator check passed for stable-baseline, changed-signal, movement-score-range, short-calibration, and array-shape cases. The candidate was aligned and its v1/v2/v3 signatures were verified; its digest matches `release-assets/SHA256SUMS.txt`.

No live XIAO test was available. The documented JSON schema and the actual endpoint field semantics, amplitude ordering, packet freshness, and sample timing are still unverified. The emulator could not start because the build environment has no `/dev/kvm`. The signal-change heuristic may miss a stationary person and may react to device, furniture, radio, or other environmental changes. It must not be described as exact human detection, occupancy, identity, or a medical system.

Espressif's [ESP-CSI overview](https://docs.espressif.com/projects/esp-techpedia/en/latest/esp-friends/solution-introduction/esp-csi/esp-csi-solution.html) and [ESP-CSI repository](https://github.com/espressif/esp-csi) describe richer CSI-based sensing approaches, including a dedicated motion/presence demo with on-site training. This app uses only the unverified amplitude-array shape documented in this project.

The earlier firmware files remain attached to [v0.1.0-alpha.1](https://github.com/AminToor87/amintoorsview/releases/tag/v0.1.0-alpha.1); they are not duplicated in this app release candidate. No project-specific license is supplied.
