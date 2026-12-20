# Architecture and data path

## Intended runtime

```text
XIAO ESP32-S3 (Wi-Fi CSI capture / HTTP endpoint)
          │ local Wi-Fi
          ▼
AminToorView Android app (signal processing on the phone)
```

The project request was to keep processing on the Android phone so that a laptop, Raspberry Pi, or runtime cloud backend would not be needed. The shared project describes a custom ESP32 HTTP endpoint and an Android client, rather than the usual RuView node-to-server UDP architecture.

## Device connection contract

- Default device address: `http://192.168.4.1`
- Endpoint: `GET /api/csi/latest`
- Example fields previously documented: `amplitudes` (array), `rssi` (dBm), `sample_rate` (samples/second), and `timestamp` (ISO-8601 string)

Example from the project discussion (illustrative only; not captured from a live board):

```json
{
  "amplitudes": [12.4, 13.1, 11.8, 14.2],
  "rssi": -48,
  "sample_rate": 20,
  "timestamp": "2026-12-16T10:00:00Z"
}
```

The firmware binaries were not accompanied by an API schema, firmware source, or a recorded live response. Treat the example as a proposed/documented contract, not independent runtime validation.

## Processing described in the project

The AminToorView Android app was described as processing the incoming signal locally to display or estimate:

- Presence detection
- Movement score
- CSI signal quality
- RSSI
- Signal trace
- Experimental breathing estimate
- Experimental heart-rate estimate

The app source and APK were not available in the shared artifact list, so these functions could not be independently reviewed here. The shared project states that full RuView DensePose/pose processing is not embedded in the mobile app. Vital-sign estimates are experimental and must not be presented as medical measurements.

## Network defaults

The project notes identify the device access point as `AminToorView-ESP32`, with default passphrase `amintoorsview`. The passphrase is part of the public firmware behavior for this build. A public release should clearly identify it as a default and restrict use to a controlled test environment until firmware with a unique/changeable passphrase is available.

## Relationship to RuView

This is described as custom AminToorView phone-processing firmware, not official RuView UDP firmware. Compatibility with RuView's regular backend, data ingestion, or full DensePose pipeline is not established by the supplied artifacts.
