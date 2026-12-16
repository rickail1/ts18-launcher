package local.ts18.desk;

/** Measure each FFT bin once, before the display bands duplicate low bins. */
public final class KickDetector {
    private final int bassEnd;
    private final int referenceEnd;
    private long previous = -1;
    private double peakPower = 400;
    private double baseline;
    private int bassPower;
    private int midPower;

    public KickDetector(int length, double rate) {
        referenceEnd = Math.min(length / 2, 1 + (int)(1000 * length / rate));
        bassEnd = Math.min(referenceEnd, Math.max(2, 1 + (int)(145 * length / rate)));
    }

    private static int power(byte[] fft, int first, int end) {
        int total = 0;
        for (int i = first; i < end; i++) {
            int real = fft[2 * i], imaginary = fft[2 * i + 1];
            total += real * real + imaginary * imaginary;
        }
        return total;
    }

    public int sample(byte[] fft, long now) {
        long elapsed = previous < 0 ? 17 : Math.max(1, now - previous);
        previous = now;
        if (elapsed >= 350) {
            baseline = 0;
            peakPower = 400;
            elapsed = 17;
        }
        bassPower = power(fft, 1, bassEnd);
        midPower = power(fft, bassEnd, referenceEnd);
        // Reject vocal transients with little bass, even on gain-normalized input.
        double share = (double)bassPower / (1 + bassPower + midPower);
        double weight = Math.max(0, (share - 0.35) / 0.65);
        peakPower = Math.max(Math.max(400, bassPower), peakPower * Math.exp(-elapsed / 850.0));
        double level = 100 * weight * bassPower / peakPower;
        double rise = Math.max(0, level - baseline);
        // Follow a falling bass line faster so the next kick can stand out.
        double timeConstant = level > baseline ? 113 : 38;
        baseline += (level - baseline) * (1 - Math.exp(-elapsed / timeConstant));
        return (int)Math.round(rise);
    }

    public int bassPower() { return bassPower; }
    public int midPower() { return midPower; }
    public double baseline() { return baseline; }
}
