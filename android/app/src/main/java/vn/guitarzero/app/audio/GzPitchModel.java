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

/**
 * Spotify Basic Pitch (Apache-2.0, assets/basic-pitch-LICENSE.txt): polyphonic note detection.
 * Input: 43844 samples at 22050 Hz (about 2 s). Output per ~11.6 ms frame: note, onset and contour posteriors.
 */
public final class GzPitchModel {
    public static final int N_IN = 43844, SR = 22050, NOTES = 88, LOW_MIDI = 21;
    private final Interpreter tfl;
    private final ByteBuffer in;
    private final int nOut;
    private final int[][] shapes;
    private int noteIdx = -1;

    public GzPitchModel(Context c) throws IOException {
        ByteBuffer model = asset(c, "nmp.tflite");
        Interpreter.Options o = new Interpreter.Options();
        o.setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
        tfl = new Interpreter(model, o);
        in = ByteBuffer.allocateDirect(N_IN * 4).order(ByteOrder.nativeOrder());
        nOut = tfl.getOutputTensorCount();
        shapes = new int[nOut][];
        for (int i = 0; i < nOut; i++) {
            Tensor t = tfl.getOutputTensor(i);
            shapes[i] = t.shape();
            String nm = t.name();
            if (shapes[i].length == 3 && shapes[i][2] == NOTES && nm != null && nm.endsWith(":1")) noteIdx = i;
        }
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
     * @param x N_IN samples at 22050 Hz, newest last
     * @return note salience 0..1 for MIDI 21..108: the maximum over frames 46–232 ms before the end
     *         (the very last frames are unreliable at the window edge)
     */
    public float[] run(float[] x) {
        in.rewind();
        for (int i = 0; i < N_IN; i++) in.putFloat(x[i]);
        in.rewind();
        Map<Integer, Object> outs = new HashMap<>();
        for (int i = 0; i < nOut; i++) outs.put(i, new float[shapes[i][0]][shapes[i][1]][shapes[i][2]]);
        tfl.runForMultipleInputsOutputs(new Object[]{in}, outs);
        int idx = noteIdx;
        if (idx < 0) { // names unknown: notes ring for many frames, onsets only at the attack, so notes sum higher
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

    public void close() { tfl.close(); }
}
