package com.amintoor.amintoorsview;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Small, environment-specific signal-change estimator for the app's amplitude-only CSI payload.
 * Its outputs are heuristics, not a validated human-presence classifier.
 */
final class CsiPresenceEstimator {
    static final int MIN_CALIBRATION_FRAMES = 20;
    private static final double MIN_SCALE = 0.01;
    private static final double MAX_NORMALIZED_DEVIATION = 10.0;

    static final class Baseline {
        final double[] center;
        final double[] scale;
        final double anomalyThreshold;
        final int frameCount;

        Baseline(double[] center, double[] scale, double anomalyThreshold, int frameCount) {
            this.center = center;
            this.scale = scale;
            this.anomalyThreshold = anomalyThreshold;
            this.frameCount = frameCount;
        }
    }

    private CsiPresenceEstimator() { }

    static Baseline calibrate(List<double[]> frames) {
        if (frames == null || frames.size() < MIN_CALIBRATION_FRAMES) return null;
        int width = frames.get(0) == null ? 0 : frames.get(0).length;
        if (width < 3) return null;

        double[] center = new double[width];
        double[] scale = new double[width];
        int minimumValid = Math.max(12, (int) Math.ceil(frames.size() * 0.75));
        for (int column = 0; column < width; column++) {
            ArrayList<Double> values = new ArrayList<>();
            for (double[] frame : frames) {
                if (frame != null && frame.length == width && Double.isFinite(frame[column])) {
                    values.add(frame[column]);
                }
            }
            if (values.size() < minimumValid) return null;
            center[column] = median(values);
            ArrayList<Double> deviations = new ArrayList<>(values.size());
            for (double value : values) deviations.add(Math.abs(value - center[column]));
            double mad = median(deviations);
            scale[column] = Math.max(mad * 1.4826, Math.max(MIN_SCALE, Math.abs(center[column]) * 0.03));
        }

        ArrayList<Double> calibrationScores = new ArrayList<>();
        for (double[] frame : frames) {
            double score = anomalyScore(frame, center, scale);
            if (Double.isFinite(score)) calibrationScores.add(score);
        }
        if (calibrationScores.size() < MIN_CALIBRATION_FRAMES) return null;
        Collections.sort(calibrationScores);
        int percentileIndex = Math.min(calibrationScores.size() - 1,
                (int) Math.ceil(calibrationScores.size() * 0.95) - 1);
        double threshold = Math.max(3.0, calibrationScores.get(percentileIndex) + 1.5);
        return new Baseline(center, scale, threshold, frames.size());
    }

    static boolean isCompatible(double[] frame, Baseline baseline) {
        return frame != null && baseline != null && frame.length == baseline.center.length;
    }

    static double anomalyScore(double[] frame, Baseline baseline) {
        if (!isCompatible(frame, baseline)) return Double.NaN;
        return anomalyScore(frame, baseline.center, baseline.scale);
    }

    /** Returns a relative 0–100 score; it is not a calibrated distance or speed. */
    static double movementScore(double[] current, double[] previous, Baseline baseline) {
        if (current == null || previous == null || current.length != previous.length || current.length < 3) {
            return Double.NaN;
        }
        double total = 0;
        int count = 0;
        for (int i = 0; i < current.length; i++) {
            if (!Double.isFinite(current[i]) || !Double.isFinite(previous[i])) continue;
            double scale;
            if (isCompatible(current, baseline)) {
                scale = baseline.scale[i];
            } else {
                scale = Math.max(MIN_SCALE, Math.abs(previous[i]) * 0.03);
            }
            total += Math.min(MAX_NORMALIZED_DEVIATION, Math.abs(current[i] - previous[i]) / scale);
            count++;
        }
        if (count < Math.max(3, current.length / 2)) return Double.NaN;
        double normalizedChange = total / count;
        return clamp((normalizedChange - 0.5) * 20.0, 0.0, 100.0);
    }

    private static double anomalyScore(double[] frame, double[] center, double[] scale) {
        if (frame == null || frame.length != center.length) return Double.NaN;
        double total = 0;
        int count = 0;
        for (int i = 0; i < frame.length; i++) {
            if (!Double.isFinite(frame[i])) continue;
            total += Math.min(MAX_NORMALIZED_DEVIATION, Math.abs(frame[i] - center[i]) / scale[i]);
            count++;
        }
        if (count < Math.max(3, frame.length / 2)) return Double.NaN;
        return total / count;
    }

    private static double median(List<Double> values) {
        Collections.sort(values);
        int middle = values.size() / 2;
        if ((values.size() & 1) == 1) return values.get(middle);
        return (values.get(middle - 1) + values.get(middle)) / 2.0;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
