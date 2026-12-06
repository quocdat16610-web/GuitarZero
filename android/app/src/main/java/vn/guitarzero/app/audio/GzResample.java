package vn.guitarzero.app.audio;

/** Band-limited resampling (windowed-sinc low-pass, then linear interpolation). Pure Java. */
public final class GzResample {
    private final double ratio; // input samples per output sample
    private final float[] taps;
    private final int half;

    public GzResample(int inRate, int outRate) {
        ratio = inRate / (double) outRate;
        double fc = Math.min(0.45 * outRate, 0.45 * inRate) / inRate; // cutoff as a fraction of the input rate
        half = 16; taps = new float[2 * half + 1];
        double sum = 0;
        for (int i = -half; i <= half; i++) {
            double x = i == 0 ? 2 * fc : Math.sin(2 * Math.PI * fc * i) / (Math.PI * i);
            double w = 0.42 + 0.5 * Math.cos(Math.PI * i / half) + 0.08 * Math.cos(2 * Math.PI * i / half); // Blackman
            taps[i + half] = (float) (x * w); sum += x * w;
        }
        for (int i = 0; i < taps.length; i++) taps[i] /= sum;
    }

    /** resample the whole of {@code in} into {@code out} (the last output lines up with the last input) */
    public void run(float[] in, float[] out) {
        int n = in.length, m = out.length;
        double start = (n - 1) - (m - 1) * ratio;
        for (int j = 0; j < m; j++) {
            double p = start + j * ratio;
            int i0 = (int) Math.floor(p); double fr = p - i0;
            out[j] = (float) ((1 - fr) * lp(in, i0) + fr * lp(in, i0 + 1));
        }
    }

    private float lp(float[] x, int i) {
        if (ratio <= 1) return i >= 0 && i < x.length ? x[i] : 0;
        double s = 0;
        for (int k = -half; k <= half; k++) { int q = i + k; if (q >= 0 && q < x.length) s += x[q] * taps[k + half]; }
        return (float) s;
    }
}
