package vn.guitarzero.app.audio;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;
import org.tensorflow.lite.gpu.CompatibilityList;
import org.tensorflow.lite.gpu.GpuDelegate;

/**
 * Spotify Basic Pitch (Apache-2.0, assets/basic-pitch-LICENSE.txt): polyphonic note detection.
 * Rebuilt from the original weights for a 33280-sample input at 22050 Hz (about 1.5 s, the shortest the
 * model's padding allows; ~25 % faster than the 2 s original, same notes). Output per ~11.6 ms frame: note, onset, contour.
 */
public final class GzPitchModel {
    public static final int SR = 22050, NOTES = 88, LOW_MIDI = 21;
    /** input length in samples, read from the model */
    public int nIn = 33280;
    private final Interpreter tfl;
    private GpuDelegate gpu;
    private ByteBuffer in;
    private final int nOut;
    private final int[][] shapes;
    private int noteIdx = -1;
    /** "gpu" or "cpu": whichever ran faster on this phone in a short test at load */
    public final String backend;
    public int cpuMs = -1, gpuMs = -1;
    public String gpuNote = "";
    // the CPU/GPU test runs once per app launch; later starts reuse its answer
    private static String sChoice = null, sNote = ""; private static int sCpu = -1, sGpu = -1;

    /** must be created and run on the same thread (the GPU delegate requires it) */
    public GzPitchModel(Context c) throws IOException {
        ByteBuffer model = asset(c, "nmp.tflite");
        Interpreter.Options o = new Interpreter.Options();
        o.setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
        if ("cpu".equals(sChoice)) {
            tfl = new Interpreter(model, o); sizeInput(tfl); backend = "cpu"; cpuMs = sCpu; gpuMs = sGpu; gpuNote = sNote;
            nOut = tfl.getOutputTensorCount(); shapes = new int[nOut][]; initOutputs(); return;
        }
        Interpreter cpu = "gpu".equals(sChoice) ? null : new Interpreter(model, o);
        if (cpu == null) gpuNote = sNote;
        cpuMs = cpu != null ? bench(cpu) : sCpu;
        Interpreter g = null;
        try {
            CompatibilityList cl = new CompatibilityList();
            if (cl.isDelegateSupportedOnThisDevice()) {
                gpu = new GpuDelegate(cl.getBestOptionsForThisDevice());
                g = new Interpreter(model, new Interpreter.Options().addDelegate(gpu));
                gpuMs = bench(g);
            } else gpuNote = "máy không hỗ trợ";
            cl.close();
        } catch (Throwable t) {
            gpuNote = t.getClass().getSimpleName();
            if (g != null) { try { g.close(); } catch (Throwable ignored) {} g = null; }
            if (gpu != null) { try { gpu.close(); } catch (Throwable ignored) {} gpu = null; }
        }
        if (g != null && gpuMs > 0 && (cpu == null || gpuMs < cpuMs * 0.85)) { tfl = g; if (cpu != null) cpu.close(); backend = "gpu"; }
        else {
            if (cpu == null) cpu = new Interpreter(model, o);
            tfl = cpu; backend = "cpu";
            if (g != null) g.close();
            if (gpu != null) { gpu.close(); gpu = null; }
        }
        sizeInput(tfl);
        sChoice = backend; sCpu = cpuMs; sGpu = gpuMs; sNote = gpuNote;
        nOut = tfl.getOutputTensorCount();
        shapes = new int[nOut][];
        initOutputs();
    }

    private void initOutputs() {
        for (int i = 0; i < nOut; i++) {
            Tensor t = tfl.getOutputTensor(i);
            shapes[i] = t.shape();
            String nm = t.name();
            if (shapes[i].length == 3 && shapes[i][2] == NOTES && nm != null && nm.endsWith(":1")) noteIdx = i;
        }
    }

    /** the input buffer must be exactly the size of the model's input tensor, or TFLite refuses it */
    private void sizeInput(Interpreter t) {
        nIn = t.getInputTensor(0).shape()[1];
        if (in == null || in.capacity() != nIn * 4) in = ByteBuffer.allocateDirect(nIn * 4).order(ByteOrder.nativeOrder());
    }

    /** one warm-up run, then the average of two timed runs, in ms */
    private int bench(Interpreter t) {
        sizeInput(t);
        in.clear();
        for (int i = 0; i < nIn; i++) in.putFloat((float) (0.1 * Math.sin(i * 0.0627))); // a 220 Hz tone
        in.rewind();
        Map<Integer, Object> outs = new HashMap<>();
        int n = t.getOutputTensorCount();
        for (int i = 0; i < n; i++) { int[] sh = t.getOutputTensor(i).shape(); outs.put(i, new float[sh[0]][sh[1]][sh[2]]); }
        t.runForMultipleInputsOutputs(new Object[]{in}, outs);
        long t0 = System.nanoTime();
        for (int k = 0; k < 2; k++) { in.rewind(); t.runForMultipleInputsOutputs(new Object[]{in}, outs); }
        return (int) ((System.nanoTime() - t0) / 2_000_000L);
    }

    private static ByteBuffer asset(Context c, String name) throws IOException {
        try (InputStream is = c.getAssets().open(name)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[16384]; int n;
            while ((n = is.read(b)) > 0) bo.write(b, 0, n);
            byte[] all = bo.toByteArray();
            ByteBuffer bb = ByteBuffer.allocateDirect(all.length).order(ByteOrder.nativeOrder());
            bb.put(all); bb.rewind();
            return bb;
        }
    }

    /**
     * @param x nIn samples at 22050 Hz, newest last
     * @return note salience 0..1 for MIDI 21..108: the maximum over frames 46–232 ms before the end
     *         (the very last frames are unreliable at the window edge)
     */
    public float[] run(float[] x) {
        in.clear();
        for (int i = 0; i < nIn; i++) in.putFloat(x[i]);
        in.rewind();
        Map<Integer, Object> outs = new HashMap<>();
        for (int i = 0; i < nOut; i++) outs.put(i, new float[shapes[i][0]][shapes[i][1]][shapes[i][2]]);
        tfl.runForMultipleInputsOutputs(new Object[]{in}, outs);
        int idx = noteIdx;
        if (idx < 0) { // names unknown (should not happen with the bundled model): take the sustained output
            double best = -1;
            for (int i = 0; i < nOut; i++) {
                if (shapes[i][2] != NOTES) continue;
                float[][] a = ((float[][][]) outs.get(i))[0]; double s = 0;
                for (float[] r : a) for (float v : r) s += v;
                if (s > best) { best = s; idx = i; }
            }
        }
        float[][] note = ((float[][][]) outs.get(idx))[0];
        int F = note.length;
        float[] sal = new float[NOTES];
        for (int f = Math.max(0, F - 20); f < F - 4; f++) for (int k = 0; k < NOTES; k++) if (note[f][k] > sal[k]) sal[k] = note[f][k];
        return sal;
    }

    public void close() { tfl.close(); if (gpu != null) gpu.close(); }
}
