package com.amintoor.amintoorsview;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** A local-only dashboard for the documented AminToorView ESP32 HTTP prototype. */
public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(7, 17, 29);
    private static final int CARD = Color.rgb(15, 29, 44);
    private static final int TILE = Color.rgb(21, 39, 57);
    private static final int TEXT = Color.rgb(238, 245, 250);
    private static final int MUTED = Color.rgb(151, 171, 188);
    private static final int TEAL = Color.rgb(72, 225, 193);
    private static final int BLUE = Color.rgb(124, 183, 255);
    private static final int AMBER = Color.rgb(255, 196, 112);
    private static final String DEFAULT_URL = "http://192.168.4.1/api/csi/latest";
    private static final long POLL_DELAY_MS = 250L;
    private static final long CALIBRATION_DURATION_MS = 15000L;
    private static final long CALIBRATION_TIMEOUT_MS = 25000L;
    private static final int PRESENCE_ON_FRAMES = 3;
    private static final int PRESENCE_OFF_FRAMES = 10;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private final ArrayDeque<Double> traceValues = new ArrayDeque<>();
    private final ArrayDeque<Double> movementWindow = new ArrayDeque<>();
    private final ArrayList<double[]> calibrationFrames = new ArrayList<>();
    private EditText endpointInput;
    private Button connectButton;
    private Button disconnectButton;
    private Button calibrateButton;
    private TextView connectionState;
    private TextView presenceValue;
    private TextView presenceDetail;
    private TextView movementValue;
    private TextView movementDetail;
    private TextView qualityValue;
    private TextView qualityDetail;
    private TextView rssiValue;
    private TextView rssiDetail;
    private TextView breathValue;
    private TextView breathDetail;
    private TextView heartValue;
    private TextView heartDetail;
    private TextView lastUpdated;
    private SignalChart signalChart;
    private ScheduledExecutorService poller;
    private ScheduledFuture<?> pollTask;
    private String endpoint = DEFAULT_URL;
    private Frame previousFrame;
    private int consecutiveFailures = 0;
    private CsiPresenceEstimator.Baseline baseline;
    private boolean calibrating = false;
    private long calibrationStartMs = 0L;
    private int presenceHighFrames = 0;
    private int presenceLowFrames = 0;
    private boolean possiblePresence = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        String saved = getPreferences(MODE_PRIVATE).getString("endpoint", DEFAULT_URL);
        if (saved != null && !saved.trim().isEmpty()) endpoint = saved;
        setContentView(buildUi());
        endpointInput.setText(endpoint);
        renderDisconnected();
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                view.setPadding(0, bars.top, 0, bars.bottom);
                return insets;
            });
        }
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        LinearLayout masthead = new LinearLayout(this);
        masthead.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("AMINTOORVIEW", 13, TEAL, true);
        brand.setLetterSpacing(0.12f);
        masthead.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView alpha = text("ALPHA  ·  LOCAL ONLY", 10, BLUE, true);
        alpha.setPadding(dp(10), dp(7), dp(10), dp(7));
        alpha.setBackground(round(TILE, 18));
        masthead.addView(alpha);
        page.addView(masthead);

        TextView title = text("Presence sensing,\nprocessed on your phone.", 29, TEXT, true);
        title.setLineSpacing(dp(2), 1.0f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(24);
        page.addView(title, titleLp);
        TextView subtitle = text("A Wi-Fi CSI dashboard for the XIAO ESP32-S3 prototype.", 14, MUTED, false);
        subtitle.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.topMargin = dp(8);
        page.addView(subtitle, subLp);

        LinearLayout deviceCard = card();
        LinearLayout.LayoutParams deviceLp = new LinearLayout.LayoutParams(-1, -2);
        deviceLp.topMargin = dp(22);
        page.addView(deviceCard, deviceLp);
        LinearLayout stateRow = new LinearLayout(this);
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView stateLabel = text("DEVICE LINK", 11, MUTED, true);
        stateLabel.setLetterSpacing(0.08f);
        stateRow.addView(stateLabel, new LinearLayout.LayoutParams(0, -2, 1));
        connectionState = text("DISCONNECTED", 11, AMBER, true);
        stateRow.addView(connectionState);
        deviceCard.addView(stateRow);
        endpointInput = new EditText(this);
        endpointInput.setSingleLine(true);
        endpointInput.setTextSize(14);
        endpointInput.setTextColor(TEXT);
        endpointInput.setHintTextColor(MUTED);
        endpointInput.setHint("http://192.168.4.1/api/csi/latest");
        endpointInput.setPadding(dp(13), dp(12), dp(13), dp(12));
        endpointInput.setBackground(round(TILE, 12));
        endpointInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        endpointInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(-1, -2);
        inputLp.topMargin = dp(13);
        deviceCard.addView(endpointInput, inputLp);
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonRowLp = new LinearLayout.LayoutParams(-1, -2);
        buttonRowLp.topMargin = dp(11);
        deviceCard.addView(buttonRow, buttonRowLp);
        connectButton = actionButton("Connect", TEAL, BG);
        disconnectButton = actionButton("Disconnect", TILE, TEXT);
        buttonRow.addView(connectButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams disconnectLp = new LinearLayout.LayoutParams(0, dp(48), 1);
        disconnectLp.leftMargin = dp(9);
        buttonRow.addView(disconnectButton, disconnectLp);
        TextView setupHint = text("Join the AminToorView-ESP32 Wi-Fi first. The phone must be on the device network.", 12, MUTED, false);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, -2);
        hintLp.topMargin = dp(11);
        deviceCard.addView(setupHint, hintLp);
        calibrateButton = actionButton("Calibrate empty room · 15 sec", TILE, TEXT);
        LinearLayout.LayoutParams calibrateLp = new LinearLayout.LayoutParams(-1, dp(44));
        calibrateLp.topMargin = dp(9);
        deviceCard.addView(calibrateButton, calibrateLp);
        calibrateButton.setEnabled(false);
        calibrateButton.setOnClickListener(v -> beginCalibration());
        connectButton.setOnClickListener(v -> connectToDevice());
        disconnectButton.setOnClickListener(v -> disconnectFromDevice(true));
        endpointInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                connectToDevice();
                return true;
            }
            return false;
        });

        sectionHeading(page, "LIVE READOUT", "Calibrate an empty room for the presence proxy");
        LinearLayout rowOne = metricRow();
        page.addView(rowOne);
        MetricTile presence = metricTile(rowOne, "PRESENCE PROXY", "CONNECT", "Connect, then calibrate", TEAL);
        presenceValue = presence.value;
        presenceDetail = presence.detail;
        MetricTile movement = metricTile(rowOne, "MOVEMENT", "—", "Relative activity · 0–100", BLUE);
        movementValue = movement.value;
        movementDetail = movement.detail;
        MetricTile quality = metricTile(rowOne, "CSI QUALITY", "—", "Frame completeness proxy", TEAL);
        qualityValue = quality.value;
        qualityDetail = quality.detail;

        LinearLayout rowTwo = metricRow();
        LinearLayout.LayoutParams rowTwoLp = new LinearLayout.LayoutParams(-1, -2);
        rowTwoLp.topMargin = dp(10);
        page.addView(rowTwo, rowTwoLp);
        MetricTile rssi = metricTile(rowTwo, "RSSI", "—", "From the frame", BLUE);
        rssiValue = rssi.value;
        rssiDetail = rssi.detail;
        MetricTile breath = metricTile(rowTwo, "BREATHING · EXP", "—", "Waiting for steady data", AMBER);
        breathValue = breath.value;
        breathDetail = breath.detail;
        MetricTile heart = metricTile(rowTwo, "HEART RATE · EXP", "—", "Experimental estimate", AMBER);
        heartValue = heart.value;
        heartDetail = heart.detail;

        LinearLayout chartCard = card();
        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(-1, -2);
        chartLp.topMargin = dp(14);
        page.addView(chartCard, chartLp);
        LinearLayout chartTitleRow = new LinearLayout(this);
        chartTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView chartTitle = text("SIGNAL TRACE", 12, TEXT, true);
        chartTitle.setLetterSpacing(0.08f);
        chartTitleRow.addView(chartTitle, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chartUnit = text("CSI amplitude", 11, MUTED, false);
        chartTitleRow.addView(chartUnit);
        chartCard.addView(chartTitleRow);
        signalChart = new SignalChart(this);
        signalChart.setContentDescription("Recent CSI amplitude signal trace");
        LinearLayout.LayoutParams graphLp = new LinearLayout.LayoutParams(-1, dp(150));
        graphLp.topMargin = dp(12);
        chartCard.addView(signalChart, graphLp);
        lastUpdated = text("Waiting for a device response", 11, MUTED, false);
        LinearLayout.LayoutParams updatedLp = new LinearLayout.LayoutParams(-1, -2);
        updatedLp.topMargin = dp(9);
        chartCard.addView(lastUpdated, updatedLp);

        LinearLayout note = card();
        note.setBackground(round(Color.rgb(34, 31, 26), 16));
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(-1, -2);
        noteLp.topMargin = dp(14);
        page.addView(note, noteLp);
        TextView noteTitle = text("PROTOTYPE NOTE", 11, AMBER, true);
        noteTitle.setLetterSpacing(0.08f);
        note.addView(noteTitle);
        TextView disclaimer = text("Calibrate with the sensing area empty. POSSIBLE means the CSI differs from that baseline; people, furniture, device movement or radio changes can all cause it. This is not exact human detection. Breathing and heart-rate values are experimental, not medical measurements.", 12, MUTED, false);
        disclaimer.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams disclaimerLp = new LinearLayout.LayoutParams(-1, -2);
        disclaimerLp.topMargin = dp(8);
        note.addView(disclaimer, disclaimerLp);
        return scroll;
    }

    private void sectionHeading(LinearLayout parent, String title, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text(title, 12, TEXT, true);
        heading.setLetterSpacing(0.09f);
        row.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView detail = text(subtitle, 10, MUTED, false);
        row.addView(detail);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(25);
        lp.bottomMargin = dp(11);
        parent.addView(row, lp);
    }

    private LinearLayout metricRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private MetricTile metricTile(LinearLayout row, String label, String initial, String detail, int accent) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(11), dp(12), dp(9), dp(12));
        tile.setBackground(round(TILE, 15));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(117), 1);
        lp.rightMargin = dp(7);
        row.addView(tile, lp);
        TextView labelView = text(label, 9, MUTED, true);
        labelView.setLetterSpacing(0.025f);
        tile.addView(labelView);
        TextView valueView = text(initial, 18, accent, true);
        valueView.setSingleLine(true);
        valueView.setMaxLines(1);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(-1, -2);
        valueLp.topMargin = dp(12);
        tile.addView(valueView, valueLp);
        TextView detailView = text(detail, 9, MUTED, false);
        detailView.setMaxLines(2);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-1, -2);
        detailLp.topMargin = dp(4);
        tile.addView(detailView, detailLp);
        return new MetricTile(valueView, detailView);
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(14), dp(14), dp(14), dp(14));
        layout.setBackground(round(CARD, 18));
        return layout;
    }

    private Button actionButton(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        button.setTextColor(foreground);
        button.setBackground(round(background, 13));
        button.setPadding(dp(8), 0, dp(8), 0);
        return button;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void connectToDevice() {
        String entered = endpointInput.getText().toString().trim();
        if (entered.isEmpty()) entered = DEFAULT_URL;
        if (!entered.contains("://")) entered = "http://" + entered;
        try {
            URL parsed = new URL(entered);
            if (!"http".equalsIgnoreCase(parsed.getProtocol()) && !"https".equalsIgnoreCase(parsed.getProtocol())) {
                setState("USE HTTP OR HTTPS", AMBER);
                return;
            }
            if (parsed.getPath() == null || parsed.getPath().isEmpty() || "/".equals(parsed.getPath())) {
                entered = entered.replaceAll("/+$", "") + "/api/csi/latest";
            }
            new URL(entered);
        } catch (Exception e) {
            setState("CHECK DEVICE URL", AMBER);
            return;
        }
        endpoint = entered;
        endpointInput.setText(endpoint);
        getPreferences(MODE_PRIVATE).edit().putString("endpoint", endpoint).apply();
        calibrating = false;
        calibrationFrames.clear();
        baseline = null;
        disconnectFromDevice(false);
        samples.clear();
        traceValues.clear();
        movementWindow.clear();
        previousFrame = null;
        presenceHighFrames = 0;
        presenceLowFrames = 0;
        possiblePresence = false;
        consecutiveFailures = 0;
        if (signalChart != null) signalChart.invalidate();
        presenceValue.setText(R.string.presence_calibrate);
        presenceDetail.setText(R.string.presence_clear_area);
        movementValue.setText("—");
        movementDetail.setText(R.string.movement_relative_range);
        calibrateButton.setText(R.string.calibration_button_default);
        setState("CONNECTING…", BLUE);
        connectButton.setEnabled(false);
        connectButton.setAlpha(0.7f);
        disconnectButton.setEnabled(true);
        calibrateButton.setEnabled(false);
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "amintoorsview-local-poll");
            t.setDaemon(true);
            return t;
        });
        pollTask = poller.scheduleWithFixedDelay(this::fetchLatestFrame, 0, POLL_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private void disconnectFromDevice(boolean updateStatus) {
        if (pollTask != null) {
            pollTask.cancel(true);
            pollTask = null;
        }
        if (poller != null) {
            poller.shutdownNow();
            poller = null;
        }
        if (connectButton != null) {
            connectButton.setEnabled(true);
            connectButton.setAlpha(1f);
        }
        if (disconnectButton != null) disconnectButton.setEnabled(false);
        if (updateStatus && connectionState != null) {
            calibrating = false;
            calibrationFrames.clear();
            setState("DISCONNECTED", AMBER);
            lastUpdated.setText(R.string.polling_stopped);
            if (presenceValue != null) presenceValue.setText(R.string.presence_unknown);
            if (presenceDetail != null) presenceDetail.setText(R.string.presence_connect_endpoint);
            if (movementValue != null) movementValue.setText("—");
            if (movementDetail != null) movementDetail.setText(R.string.movement_no_frames);
            if (calibrateButton != null) calibrateButton.setEnabled(false);
            if (calibrateButton != null) calibrateButton.setText(R.string.calibration_button_default);
        }
    }

    private void beginCalibration() {
        if (poller == null || previousFrame == null) {
            presenceValue.setText(R.string.presence_unknown);
            presenceDetail.setText(R.string.presence_connect_frames);
            return;
        }
        baseline = null;
        calibrating = true;
        calibrationFrames.clear();
        calibrationStartMs = SystemClock.elapsedRealtime();
        presenceHighFrames = 0;
        presenceLowFrames = 0;
        possiblePresence = false;
        movementWindow.clear();
        calibrateButton.setEnabled(false);
        calibrateButton.setText(R.string.calibration_button_running);
        presenceValue.setText(R.string.presence_calibrating);
        presenceDetail.setText(R.string.calibration_instruction);
    }

    private void collectCalibrationFrame(Frame frame) {
        if (!calibrating) return;
        if (frame.validCount >= 3 && frame.amplitudes.length >= 3) {
            calibrationFrames.add(frame.amplitudes.clone());
        }
        long elapsed = frame.timeMs - calibrationStartMs;
        int seconds = (int) Math.min(15L, Math.max(0L, elapsed / 1000L));
        presenceDetail.setText(getResources().getQuantityString(
                R.plurals.calibration_progress, calibrationFrames.size(), seconds, calibrationFrames.size()));

        if (elapsed >= CALIBRATION_DURATION_MS && calibrationFrames.size() >= CsiPresenceEstimator.MIN_CALIBRATION_FRAMES) {
            baseline = CsiPresenceEstimator.calibrate(calibrationFrames);
            calibrating = false;
            calibrateButton.setEnabled(true);
            calibrateButton.setText(R.string.calibration_button_recalibrate);
            if (baseline == null) {
                presenceValue.setText(R.string.presence_low_data);
                presenceDetail.setText(R.string.calibration_shape_error);
                return;
            }
            presenceValue.setText(R.string.presence_no_change);
            presenceDetail.setText(getResources().getQuantityString(
                    R.plurals.calibration_saved, baseline.frameCount, baseline.frameCount));
            movementWindow.clear();
            presenceHighFrames = 0;
            presenceLowFrames = 0;
            possiblePresence = false;
        } else if (elapsed >= CALIBRATION_TIMEOUT_MS) {
            calibrating = false;
            calibrationFrames.clear();
            calibrateButton.setEnabled(true);
            calibrateButton.setText(R.string.calibration_button_retry);
            presenceValue.setText(R.string.presence_low_data);
            presenceDetail.setText(R.string.calibration_need_frames);
        }
    }

    private void fetchLatestFrame() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(1600);
            connection.setReadTimeout(1600);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Cache-Control", "no-cache");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
            StringBuilder body = new StringBuilder();
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            JSONObject root = new JSONObject(body.toString());
            JSONObject payload = root.optJSONObject("data");
            if (payload == null) payload = root;
            JSONArray array = payload.optJSONArray("amplitudes");
            if (array == null) throw new IllegalStateException("No amplitudes array in response");
            if (array.length() == 0) throw new IllegalStateException("Empty amplitudes array");
            double[] amplitudes = new double[Math.min(array.length(), 512)];
            double sum = 0;
            int valid = 0;
            for (int i = 0; i < amplitudes.length; i++) {
                double value = array.optDouble(i, Double.NaN);
                if (Double.isFinite(value)) {
                    amplitudes[i] = value;
                    sum += value;
                    valid++;
                } else {
                    amplitudes[i] = Double.NaN;
                }
            }
            if (valid == 0) throw new IllegalStateException("No numeric amplitude values");
            double mean = sum / valid;
            double rawRssi = payload.optDouble("rssi", Double.NaN);
            Double rssi = Double.isFinite(rawRssi) ? rawRssi : null;
            double rate = payload.optDouble("sample_rate", 0.0);
            if (!Double.isFinite(rate) || rate < 0) rate = 0.0;
            String stamp = payload.optString("timestamp", "");
            Frame frame = new Frame(amplitudes, valid, mean, rssi, rate, stamp, SystemClock.elapsedRealtime());
            consecutiveFailures = 0;
            mainHandler.post(() -> acceptFrame(frame));
        } catch (Exception e) {
            consecutiveFailures++;
            String message = shortError(e);
            mainHandler.post(() -> showFetchError(message));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String shortError(Exception e) {
        String message = e.getMessage();
        if (message == null || message.trim().isEmpty()) return e.getClass().getSimpleName();
        if (message.length() > 68) message = message.substring(0, 65) + "…";
        return message;
    }

    private void acceptFrame(Frame frame) {
        if (isFinishing()) return;
        double movement = previousFrame == null ? Double.NaN
                : CsiPresenceEstimator.movementScore(frame.amplitudes, previousFrame.amplitudes, baseline);
        if (Double.isFinite(movement)) {
            movementWindow.addLast(movement);
            while (movementWindow.size() > 8) movementWindow.removeFirst();
        }
        previousFrame = frame;
        collectCalibrationFrame(frame);
        samples.addLast(new Sample(frame.timeMs, frame.mean));
        while (!samples.isEmpty() && (frame.timeMs - samples.peekFirst().timeMs > 65000L || samples.size() > 420)) {
            samples.removeFirst();
        }
        traceValues.addLast(frame.mean);
        while (traceValues.size() > 100) traceValues.removeFirst();

        double quality = Math.min(100.0, (Math.min(frame.validCount, 64) / 64.0) * 68.0 + (Math.min(frame.sampleRate, 20.0) / 20.0) * 32.0);
        updatePresenceState(frame);
        if (movementWindow.isEmpty()) {
            movementValue.setText("—");
        } else {
            double smoothedMovement = 0;
            for (double value : movementWindow) smoothedMovement += value;
            smoothedMovement /= movementWindow.size();
            movementValue.setText(String.format(Locale.US, "%.0f / 100", smoothedMovement));
        }
        movementDetail.setText(baseline == null
                ? R.string.movement_relative_uncalibrated
                : R.string.movement_relative_smoothed);
        qualityValue.setText(String.format(Locale.US, "%.0f%%", quality));
        qualityDetail.setText(getResources().getQuantityString(R.plurals.quality_completeness, frame.validCount, frame.validCount));
        rssiValue.setText(frame.rssi == null ? "—" : String.format(Locale.US, "%.0f dBm", frame.rssi));
        rssiDetail.setText(frame.rssi == null ? "Not in response" : "Reported by device");
        if (!calibrating) calibrateButton.setEnabled(true);
        updateExperimentalEstimates();
        setState("DEVICE CONNECTED", TEAL);
        lastUpdated.setText(frame.timestamp.isEmpty()
                ? getResources().getQuantityString(R.plurals.local_read_frames, samples.size(), samples.size())
                : getString(R.string.device_timestamp, frame.timestamp));
        signalChart.setValues(new ArrayList<>(traceValues));
    }

    private void updatePresenceState(Frame frame) {
        if (calibrating) {
            presenceValue.setText(R.string.presence_setting);
            return;
        }
        if (baseline == null) {
            presenceValue.setText(R.string.presence_calibrate);
            presenceDetail.setText(R.string.presence_clear_area);
            return;
        }
        if (!CsiPresenceEstimator.isCompatible(frame.amplitudes, baseline)) {
            presenceValue.setText(R.string.presence_low_data);
            presenceDetail.setText(R.string.presence_layout_changed);
            return;
        }
        double anomaly = CsiPresenceEstimator.anomalyScore(frame.amplitudes, baseline);
        if (!Double.isFinite(anomaly)) {
            presenceValue.setText(R.string.presence_low_data);
            presenceDetail.setText(R.string.presence_need_values);
            return;
        }
        if (anomaly >= baseline.anomalyThreshold) {
            presenceHighFrames++;
            presenceLowFrames = 0;
        } else {
            presenceHighFrames = 0;
            presenceLowFrames++;
        }
        if (presenceHighFrames >= PRESENCE_ON_FRAMES) possiblePresence = true;
        if (presenceLowFrames >= PRESENCE_OFF_FRAMES) possiblePresence = false;
        presenceValue.setText(possiblePresence ? R.string.presence_possible : R.string.presence_no_change);
        presenceDetail.setText(possiblePresence
                ? R.string.presence_signal_differs
                : R.string.presence_no_strong_change);
    }

    private void updateExperimentalEstimates() {
        Estimate respiration = estimateFrequency(new ArrayList<>(samples), 0.10, 0.50, 18.0, 1.0);
        if (respiration != null) {
            breathValue.setText(String.format(Locale.US, "%.0f /min", respiration.hz * 60.0));
            breathDetail.setText(String.format(Locale.US, "Experimental · peak %.1f", respiration.quality));
        } else {
            breathValue.setText(R.string.breathing_unavailable);
            breathDetail.setText(R.string.breathing_waiting);
        }
        Estimate heart = estimateFrequency(new ArrayList<>(samples), 0.80, 2.20, 24.0, 4.5);
        if (heart != null) {
            heartValue.setText(String.format(Locale.US, "%.0f bpm", heart.hz * 60.0));
            heartDetail.setText(String.format(Locale.US, "Experimental · peak %.1f", heart.quality));
        } else {
            heartValue.setText(R.string.heart_unavailable);
            heartDetail.setText(R.string.heart_waiting);
        }
    }

    /** Lomb-style frequency scan over irregularly-timed frame means; intentionally conservative. */
    private Estimate estimateFrequency(List<Sample> data, double minHz, double maxHz, double minSpanSeconds, double minSampleHz) {
        if (data.size() < 60) return null;
        Sample first = data.get(0);
        Sample last = data.get(data.size() - 1);
        double span = (last.timeMs - first.timeMs) / 1000.0;
        double effectiveRate = (data.size() - 1) / Math.max(span, 0.001);
        if (span < minSpanSeconds || effectiveRate < minSampleHz) return null;
        double meanT = 0;
        double meanY = 0;
        for (Sample sample : data) {
            meanT += (sample.timeMs - first.timeMs) / 1000.0;
            meanY += sample.value;
        }
        meanT /= data.size();
        meanY /= data.size();
        double covariance = 0;
        double varianceT = 0;
        for (Sample sample : data) {
            double t = (sample.timeMs - first.timeMs) / 1000.0 - meanT;
            covariance += t * (sample.value - meanY);
            varianceT += t * t;
        }
        double slope = varianceT > 0 ? covariance / varianceT : 0;
        double totalPower = 0;
        for (Sample sample : data) {
            double t = (sample.timeMs - first.timeMs) / 1000.0;
            double detrended = sample.value - meanY - slope * (t - meanT);
            totalPower += detrended * detrended;
        }
        if (totalPower < 1e-8) return null;
        double bestPower = 0;
        double bestHz = 0;
        double powerSum = 0;
        int bins = 0;
        double step = Math.max(0.015, 1.0 / span / 2.0);
        for (double hz = minHz; hz <= maxHz; hz += step) {
            double cosine = 0;
            double sine = 0;
            for (Sample sample : data) {
                double t = (sample.timeMs - first.timeMs) / 1000.0;
                double detrended = sample.value - meanY - slope * (t - meanT);
                double phase = 2.0 * Math.PI * hz * t;
                cosine += detrended * Math.cos(phase);
                sine += detrended * Math.sin(phase);
            }
            double power = cosine * cosine + sine * sine;
            powerSum += power;
            bins++;
            if (power > bestPower) {
                bestPower = power;
                bestHz = hz;
            }
        }
        double averagePower = bins == 0 ? 0 : powerSum / bins;
        double peakRatio = averagePower > 0 ? bestPower / averagePower : 0;
        if (bestHz <= 0 || peakRatio < 2.4) return null;
        double bpm = bestHz * 60.0;
        if (minHz < 0.5 && (bpm < 6 || bpm > 30)) return null;
        if (minHz >= 0.5 && (bpm < 48 || bpm > 132)) return null;
        return new Estimate(bestHz, peakRatio);
    }

    private void showFetchError(String message) {
        if (isFinishing() || poller == null) return;
        if (consecutiveFailures == 1) setState("WAITING FOR DEVICE", AMBER);
        if (consecutiveFailures >= 3) {
            setState(getString(R.string.device_no_response, message.toUpperCase(Locale.US)), AMBER);
            presenceValue.setText(R.string.presence_unknown);
            presenceDetail.setText(R.string.presence_stale_data);
            movementValue.setText("—");
            movementDetail.setText(R.string.movement_waiting_fresh);
            movementWindow.clear();
            previousFrame = null;
            possiblePresence = false;
            presenceHighFrames = 0;
            presenceLowFrames = 0;
            calibrating = false;
            calibrationFrames.clear();
            calibrateButton.setEnabled(false);
        }
        lastUpdated.setText(getString(R.string.fetch_error, message));
    }

    private void setState(String value, int color) {
        if (connectionState != null) {
            connectionState.setText(value);
            connectionState.setTextColor(color);
        }
    }

    private void renderDisconnected() {
        setState("DISCONNECTED", AMBER);
        if (disconnectButton != null) disconnectButton.setEnabled(false);
        if (presenceValue != null) presenceValue.setText(R.string.presence_unknown);
        if (presenceDetail != null) presenceDetail.setText(R.string.presence_connect_endpoint);
        if (movementValue != null) movementValue.setText("—");
        if (movementDetail != null) movementDetail.setText(R.string.movement_no_frames);
        if (calibrateButton != null) calibrateButton.setEnabled(false);
    }

    @Override
    protected void onDestroy() {
        disconnectFromDevice(false);
        super.onDestroy();
    }

    private static final class MetricTile {
        final TextView value;
        final TextView detail;
        MetricTile(TextView value, TextView detail) {
            this.value = value;
            this.detail = detail;
        }
    }

    private static final class Frame {
        final double[] amplitudes;
        final int validCount;
        final double mean;
        final Double rssi;
        final double sampleRate;
        final String timestamp;
        final long timeMs;
        Frame(double[] amplitudes, int validCount, double mean, Double rssi, double sampleRate, String timestamp, long timeMs) {
            this.amplitudes = amplitudes;
            this.validCount = validCount;
            this.mean = mean;
            this.rssi = rssi;
            this.sampleRate = sampleRate;
            this.timestamp = timestamp;
            this.timeMs = timeMs;
        }
    }

    private static final class Sample {
        final long timeMs;
        final double value;
        Sample(long timeMs, double value) {
            this.timeMs = timeMs;
            this.value = value;
        }
    }

    private static final class Estimate {
        final double hz;
        final double quality;
        Estimate(double hz, double quality) {
            this.hz = hz;
            this.quality = quality;
        }
    }

    private final class SignalChart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final Path path = new Path();
        private List<Double> values = new ArrayList<>();
        SignalChart(Activity context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }
        void setValues(List<Double> latest) {
            values = latest;
            invalidate();
        }
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = dp(8);
            float left = pad;
            float top = pad;
            float right = getWidth() - pad;
            float bottom = getHeight() - pad;
            bounds.set(0, 0, getWidth(), getHeight());
            paint.setColor(Color.rgb(11, 24, 37));
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(bounds, dp(12), dp(12), paint);
            paint.setColor(Color.rgb(34, 54, 71));
            paint.setStrokeWidth(dp(1));
            for (int i = 1; i <= 3; i++) {
                float y = top + (bottom - top) * i / 4f;
                canvas.drawLine(left, y, right, y, paint);
            }
            if (values.size() < 2) {
                paint.setColor(MUTED);
                paint.setTextSize(dp(12));
                canvas.drawText("Signal trace appears when frames arrive", left + dp(8), (top + bottom) / 2f, paint);
                return;
            }
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (double value : values) {
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
            if (max - min < 0.00001) {
                min -= 0.5;
                max += 0.5;
            } else {
                double margin = (max - min) * 0.12;
                min -= margin;
                max += margin;
            }
            path.reset();
            for (int i = 0; i < values.size(); i++) {
                float x = left + (right - left) * i / (values.size() - 1f);
                float y = bottom - (float) ((values.get(i) - min) / (max - min)) * (bottom - top);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            paint.setColor(TEAL);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            float x = right;
            float y = bottom - (float) ((values.get(values.size() - 1) - min) / (max - min)) * (bottom - top);
            paint.setColor(TEAL);
            canvas.drawCircle(x, y, dp(3), paint);
        }
    }
}
