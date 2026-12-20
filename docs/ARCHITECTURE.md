# Architecture and data path

## Intended runtime

```text
XIAO ESP32-S3 (Wi-Fi CSI capture / HTTP endpoint)
          │ local Wi-Fi
          ▼
AminToorView Android app (polling, calibration, heuristics and display on phone)
```

Signal processing remains on the phone; there is no laptop, Raspberry Pi, or runtime cloud backend. This is a custom direct-to-phone HTTP integration, not the usual RuView node-to-server UDP architecture.

## Device connection contract

- Default address: `http://192.168.4.1`
- Endpoint: `GET /api/csi/latest`
- Expected JSON fields: `amplitudes` (numeric array, required), `rssi` (dBm, optional), `sample_rate` (samples/second, optional), and `timestamp` (string, optional).
- The app accepts the data at the response root or within a top-level `data` object.

Illustrative example only; this was not captured from a live board:

```json
{
  "amplitudes": [12.4, 13.1, 11.8, 14.2],
  "rssi": -48,
  "sample_rate": 20,
  "timestamp": "2026-12-16T10:00:00Z"
}
```

The supplied firmware artifacts contain no API schema, source, or recorded live response. The app parses the documented shape, but the contract and ordering/meaning of amplitude entries have not been confirmed on hardware.

## Phone-side processing

The operator first connects to the local endpoint and captures an empty-room baseline: 15 seconds, with at least 20 valid amplitude frames. `CsiPresenceEstimator` computes a per-index median and robust deviation scale (MAD), then sets an anomaly threshold from the calibration frames. Baseline data is kept in memory and reset on reconnect or app restart.

- **Presence proxy:** a frame whose average normalized deviation exceeds the baseline threshold contributes evidence. The UI reports `POSSIBLE` after three consecutive high frames and clears after ten consecutive low frames. This means “the amplitude pattern changed from the calibrated baseline,” not confirmed human presence. It cannot prove the room is empty; stationary people may be missed and non-human or environmental changes can trigger it.
- **Movement score:** consecutive-frame amplitude changes are normalized by the baseline noise scale when calibrated, smoothed across recent observations, and displayed as a relative 0–100 index. It is not speed, distance, or a calibrated magnitude. Before calibration it is explicitly uncalibrated.
- **Data quality / stale state:** the app shows low-data or unknown states for insufficient valid values, changed amplitude-array length, or repeated request failures. After three consecutive failed requests it suppresses movement and presence output until fresh frames return.
- **CSI quality proxy:** based on valid amplitude count and the reported sample rate; not SNR.
- **RSSI:** displayed when provided but not used as evidence of presence.
- **Signal trace:** rolling mean amplitude per received HTTP response.
- **Experimental breathing / heart-rate estimates:** conservative frequency scans over the phone's frame-mean history. These remain experimental and are not medical measurements.

Espressif's [ESP-CSI overview](https://docs.espressif.com/projects/esp-techpedia/en/latest/esp-friends/solution-introduction/esp-csi/esp-csi-solution.html) describes richer channel information, and its [ESP-CSI repository](https://github.com/espressif/esp-csi) includes a dedicated motion/presence demo with on-site training. The app's described endpoint exposes only numeric amplitudes plus optional metadata, without confirmed phase, packet identity, or stable sampling semantics. This lightweight detector cannot reproduce or claim the accuracy of a validated human-sensing pipeline.

## Network defaults and safety

The project notes identify the device access point as `AminToorView-ESP32`, with the firmware's public default passphrase embedded in the existing image. Use only in a controlled test setting; do not treat it as secure. The app must be used on the ESP32's Wi-Fi network and does not configure or join it itself.

The app requests only Android's `INTERNET` permission for its configured HTTP request. It has no account, telemetry, advertising, network-state, location, microphone, camera, or cloud-upload path.

## Relationship to RuView

This is custom AminToorView phone-processing firmware/app integration, not official RuView UDP firmware. Compatibility with RuView's regular backend, data ingestion, or full DensePose pipeline is not established by the supplied artifacts.
