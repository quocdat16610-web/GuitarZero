package vn.guitarzero.app.audio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure-Java real-time guitar analysis, no Android classes so it can be tested on a desktop JVM.
 * Feed mono float samples with {@link #push}; it reports exact onsets as they happen and,
 * every frame hop, the pitch (McLeod NSDF), the spectral peaks and the level, the same
 * features the web app computed in JavaScript, so its chord logic works unchanged.
 */
public final class GzDsp {
    public interface Listener {
        /** a pick or strum started at absolute sample index {@code sample} */
        void onOnset(long sample, float strength);
        /** analysis of the newest audio; {@code sample} is the index just after the newest sample */
        void onFrame(long sample, Frame f);
    }

    public static final class Frame {
        public float rms;
        public float pitch, clarity; // pitch 0 = none
        public float[] peakF = new float[0], peakV = new float[0];
    }

    public final int sr;
    private final Listener out;
    private static final int RING = 8192, B = 128;
    private final float[] ring = new float[RING];
    private long total = 0;
    private final int frameHop;
    private int sinceFrame = 0;

    // onset state (block energies of 128 samples)
    private final float[] e = new float[64];   // raw block energy, circular, index by block number
    private final float[] es = new float[64];  // 3-block smoothed energy
    private final float[] h = new float[64], hs = new float[64]; // same for the first difference (high frequencies: the pick noise)
    private double hAcc = 0; private float prevX = 0;
    private long nBlk = 0;
    private int blkFill = 0;
    private double blkAcc = 0;
    private float onPk = 0;
    private final float pkDecay;
    private long candBlk = -1; private float candR = 0; private int candAge = 0;
    private long lastOnSample = -1000000;

    public GzDsp(int sampleRate, int framesPerSecond, Listener l) {
        sr = sampleRate; out = l; frameHop = Math.max(256, sampleRate / framesPerSecond);
        pkDecay = (float) Math.pow(0.5, (B / (double) sr) / 0.6);
    }

    public long samples() { return total; }

    public void push(float[] x, int n) {
        for (int i = 0; i < n; i++) {
            float v = x[i];
            ring[(int) (total & (RING - 1))] = v; total++;
            blkAcc += v * v; float dv = v - prevX; prevX = v; hAcc += dv * dv;
            if (++blkFill == B) { blockDone((float) (blkAcc / B), (float) (hAcc / B)); blkAcc = 0; hAcc = 0; blkFill = 0; }
            if (++sinceFrame >= frameHop) { sinceFrame = 0; frame(); }
        }
    }

    /** copy the newest {@code n} samples (n ≤ 8192) */
    public void latest(float[] dst, int n) {
        long s = total - n;
        for (int i = 0; i < n; i++) { long k = s + i; dst[i] = k < 0 ? 0 : ring[(int) (k & (RING - 1))]; }
    }

    private float E(long b) { return b < 0 || b < nBlk - 63 ? 0 : e[(int) (b & 63)]; }
    private float S(long b) { return b < 0 || b < nBlk - 63 ? 0 : es[(int) (b & 63)]; }
    private float H(long b) { return b < 0 || b < nBlk - 63 ? 0 : h[(int) (b & 63)]; }
    private float HS(long b) { return b < 0 || b < nBlk - 63 ? 0 : hs[(int) (b & 63)]; }

    private void blockDone(float energy, float hf) {
        long b = nBlk++;
        e[(int) (b & 63)] = energy; h[(int) (b & 63)] = hf;
        // smoothed energy of the previous block is final now that its right neighbour exists
        long c = b - 1; if (c < 1) return;
        float sm = (E(c - 1) + E(c) + E(c + 1)) / 3f;
        es[(int) (c & 63)] = sm;
        float hm = (H(c - 1) + H(c) + H(c + 1)) / 3f; hs[(int) (c & 63)] = hm;
        onPk *= pkDecay; if (sm > onPk) onPk = sm;
        if (c < 13) return;
        float pre = (S(c - 6) + S(c - 5) + S(c - 4) + S(c - 3)) / 4f + 1e-7f;
        float far = (S(c - 12) + S(c - 11) + S(c - 10) + S(c - 9)) / 4f;
        float hpre = (HS(c - 6) + HS(c - 5) + HS(c - 4) + HS(c - 3)) / 4f + 1e-9f, hfar = (HS(c - 12) + HS(c - 11) + HS(c - 10) + HS(c - 9)) / 4f;
        float rr = sm / pre, rh = hm / hpre, r = Math.max(rr / 2, rh);
        // a new strum on ringing strings barely raises the level, but its pick noise raises the high band a lot
        boolean ok = sm > 1.5e-4f && sm >= onPk * 0.2f && ((rr >= 6 && sm > far * 2) || (rh >= 3 && hm > hfar * 1.8f));
        if (ok && (candBlk < 0 || r > candR)) { if (candBlk < 0) candAge = 0; candBlk = c; candR = r; }
        if (candBlk >= 0 && (++candAge > 4 || !ok)) {
            long b0 = candBlk;
            while (b0 > c - 60 && b0 > 4 && S(b0 - 1) > S(b0 - 5) * 3) b0--; // back to the start of the rise
            long smp = b0 * B;
            if (smp - lastOnSample > 0.07 * sr) { lastOnSample = smp; out.onOnset(smp, candR); }
            candBlk = -1; candR = 0;
        }
    }

    // ---------- frame analysis ----------
    private final float[] win = new float[RING];
    private final double[] re = new double[RING * 2], im = new double[RING * 2];
    private final float[] hann = new float[RING];
    { for (int i = 0; i < RING; i++) hann[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (RING - 1))); }

    private void frame() {
        latest(win, RING);
        Frame f = new Frame();
        double s = 0; for (int i = RING / 2; i < RING; i++) s += win[i] * win[i];
        f.rms = (float) Math.sqrt(s / (RING / 2));
        if (f.rms > 0.008f) pitch(win, RING / 2, RING / 2, f);
        if (f.rms > 0.01f) peaks(f);
        out.onFrame(total, f);
    }

    /** McLeod normalised square difference via FFT autocorrelation (same as the web app) */
    private void pitch(float[] buf, int off, int N, Frame f) {
        int minL = sr / 1100, maxL = Math.min(sr / 70, N >> 1);
        int M = 1; while (M < 2 * N) M <<= 1;
        Arrays.fill(re, 0, M, 0); Arrays.fill(im, 0, M, 0);
        double[] cs = new double[N + 1];
        for (int i = 0; i < N; i++) { double v = buf[off + i]; re[i] = v; cs[i + 1] = cs[i] + v * v; }
        fft(re, im, M);
        for (int i = 0; i < M; i++) { re[i] = re[i] * re[i] + im[i] * im[i]; im[i] = 0; }
        fft(re, im, M);
        float[] ns = new float[maxL + 2];
        for (int t = minL; t <= maxL + 1; t++) { double m = cs[N - t] + cs[N] - cs[t]; ns[t] = m != 0 ? (float) (2 * (re[t] / M) / m) : 0; }
        int t = minL; while (t <= maxL && ns[t] > 0) t++; if (t > maxL) return;
        List<int[]> pk = new ArrayList<>(); List<Float> pv = new ArrayList<>();
        float best = -1; int bt = 0; boolean pos = false;
        for (; t <= maxL; t++) {
            if (ns[t] > 0) { pos = true; if (ns[t] > best) { best = ns[t]; bt = t; } }
            else if (pos) { pk.add(new int[]{bt}); pv.add(best); pos = false; best = -1; }
        }
        if (pos) { pk.add(new int[]{bt}); pv.add(best); }
        if (pk.isEmpty()) return;
        float mx = 0; for (float v : pv) mx = Math.max(mx, v);
        int k = -1; float kv = 0;
        for (int i = 0; i < pk.size(); i++) if (pv.get(i) >= 0.88f * mx) { k = pk.get(i)[0]; kv = pv.get(i); break; }
        if (k < 1 || kv < 0.6f) return;
        float a = ns[k - 1], b = ns[k], c = ns[k + 1];
        float den = a - 2 * b + c, sh = den != 0 ? (a - c) / (2 * den) : 0;
        f.pitch = sr / (k + sh); f.clarity = kv;
    }

    /** spectral peaks 70–1800 Hz, ≥ 4 % of the biggest, log-parabolic interpolation */
    private void peaks(Frame f) {
        int N = RING;
        for (int i = 0; i < N; i++) { re[i] = win[i] * hann[i]; im[i] = 0; }
        fft(re, im, N);
        float[] m = new float[N / 2];
        for (int i = 0; i < N / 2; i++) m[i] = (float) Math.hypot(re[i], im[i]);
        int lo = (int) Math.ceil(70.0 * N / sr), hi = (int) Math.floor(1800.0 * N / sr);
        float mx = 0; for (int k = lo; k <= hi; k++) mx = Math.max(mx, m[k]);
        if (mx == 0) return;
        float[] pf = new float[96], pvv = new float[96]; int n = 0;
        for (int k = lo + 1; k < hi && n < 96; k++) {
            float v = m[k]; if (v < mx * 0.04f || v < m[k - 1] || v < m[k + 1]) continue;
            double la = Math.log(m[k - 1] + 1e-9), lb = Math.log(v + 1e-9), lc = Math.log(m[k + 1] + 1e-9);
            double d = la - 2 * lb + lc, sh = d != 0 ? (la - lc) / (2 * d) : 0; sh = Math.max(-0.5, Math.min(0.5, sh));
            pf[n] = (float) ((k + sh) * sr / N); pvv[n] = v; n++;
        }
        f.peakF = Arrays.copyOf(pf, n); f.peakV = Arrays.copyOf(pvv, n);
    }

    /** in-place iterative radix-2 complex FFT on the first n entries */
    static void fft(double[] re, double[] im, int n) {
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1; for (; (j & bit) != 0; bit >>= 1) j ^= bit; j ^= bit;
            if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len, wr = Math.cos(ang), wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int j = 0; j < len / 2; j++) {
                    int a = i + j, b = a + len / 2;
                    double tr = re[b] * cr - im[b] * ci, ti = re[b] * ci + im[b] * cr;
                    re[b] = re[a] - tr; im[b] = im[a] - ti; re[a] += tr; im[a] += ti;
                    double ncr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = ncr;
                }
            }
        }
    }
}
