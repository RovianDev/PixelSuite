package io.github.pixelsuite;

public final class GoogleCameraShutterStepTest {
    private static long atDenominator(int denominator) {
        return Math.round(1_000_000_000d / denominator);
    }

    private static double denominator(long shutterNs) {
        return 1_000_000_000d / shutterNs;
    }

    private static void expect(int expectedDenominator, long actualNs, String message) {
        double actual = denominator(actualNs);
        if (Math.abs(actual - expectedDenominator) > 0.01d) {
            throw new AssertionError(message + ": expected 1/" + expectedDenominator + ", got 1/" + actual);
        }
    }

    public static void main(String[] args) {
        if (GoogleCameraShutter.normalizeShutterDenominator(0)
                    != GoogleCameraShutter.DEFAULT_SHUTTER_DENOMINATOR
                || GoogleCameraShutter.normalizeShutterDenominator(100001)
                    != GoogleCameraShutter.DEFAULT_SHUTTER_DENOMINATOR
                || GoogleCameraShutter.normalizeShutterDenominator(90) != 90
                || GoogleCameraShutter.shutterPresetNs(60) != 16_666_667L) {
            throw new AssertionError("the default 1/N preset must be validated and converted to nanoseconds");
        }
        expect(55, GoogleCameraShutter.nextShutterValue(atDenominator(60), true), "+ slows 1/60 by five");
        expect(45, GoogleCameraShutter.nextShutterValue(atDenominator(50), true), "+ keeps five-step slow range");
        expect(65, GoogleCameraShutter.nextShutterValue(atDenominator(60), false), "- speeds 1/60 by five");
        expect(95, GoogleCameraShutter.nextShutterValue(atDenominator(100), true), "+ crosses 1/100 by five");
        expect(110, GoogleCameraShutter.nextShutterValue(atDenominator(100), false), "- crosses 1/100 by ten");
        expect(115, GoogleCameraShutter.nextShutterValue(atDenominator(125), true), "+ uses ten in fast range");
        expect(135, GoogleCameraShutter.nextShutterValue(atDenominator(125), false), "- uses ten in fast range");
        if (GoogleCameraShutter.nextShutterValue(0L, true) != 0L) {
            throw new AssertionError("invalid shutter values must not produce a step");
        }
        if (GoogleCameraShutter.shouldShowResetButton(null)
                || GoogleCameraShutter.shouldShowResetButton(Long.valueOf(0L))
                || GoogleCameraShutter.shouldShowResetButton(Long.valueOf(60_000_000_001L))
                || !GoogleCameraShutter.shouldShowResetButton(Long.valueOf(atDenominator(60)))) {
            throw new AssertionError("the Reset action must appear only while a valid manual shutter value is active");
        }
        if (GoogleCameraShutter.clampShutterValue(20L, 10L, 30L) != 20L
                || GoogleCameraShutter.clampShutterValue(5L, 10L, 30L) != 10L
                || GoogleCameraShutter.clampShutterValue(35L, 10L, 30L) != 30L
                || GoogleCameraShutter.clampShutterValue(20L, 30L, 10L) != 0L) {
            throw new AssertionError("shutter values must be clamped against Camera's nanosecond range");
        }
        System.out.println("PASS: custom shutter steps, 1/N preset conversion, Auto/manual Reset visibility, nanosecond range clamp and invalid-input guards");
    }
}
