package vn.guitarzero.app.audio;

import android.Manifest;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTimestamp;
import android.media.MediaRecorder;
import android.os.Process;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/**
 * Native microphone for Guitar Zero: AudioRecord (unprocessed source when the phone has one) read in 5 ms hops,
 * analysed by {@link GzDsp}, with Basic Pitch ({@link GzPitchModel}) 4 times a second for chords.
 * Events to the web app: "frame" (~50/s) and "onset" (each pick or strum). Times are CLOCK_MONOTONIC nanoseconds
 * of the moment the sound reached the microphone ("ns"), plus the send time ("now") so the page can map clocks.
 */
@CapacitorPlugin(name = "GzAudio", permissions = { @Permission(alias = "microphone", strings = { Manifest.permission.RECORD_AUDIO }) })
public class GzAudioPlugin extends Plugin {
    private volatile boolean running = false, useAi = true;
    private AudioRecord rec;
    private Thread th, aiTh;
    private GzDsp dsp;
    private int sr, hop;
    private String source = "";
    // capture-time mapping
    private final AudioTimestamp ts = new AudioTimestamp();
    private volatile long tsFrame = -1, tsNano = 0, fbFrame = 0, fbNano = 0;
    // 2 s history for the model
    private float[] hist;
    private long histPos = 0;
    private final Object histLock = new Object();
    private volatile long loudUntil = 0;
    // model
    private GzPitchModel model;
    private String aiState = "off";
    private volatile float[] bpPending;
    private volatile long bpNs;
    private volatile int bpMs;
    // run the model ~0.28 s after each strum (when the chord is ringing), plus a slow 1/s refresh while you play
    private volatile long aiDue = Long.MAX_VALUE, aiLast = 0;

    @PluginMethod
    public void start(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) { requestPermissionForAlias("microphone", call, "micPerm"); return; }
        doStart(call);
    }

    @PermissionCallback
    private void micPerm(PluginCall call) {
        if (getPermissionState("microphone") == PermissionState.GRANTED) doStart(call);
        else call.reject("Chưa cho phép micro");
    }

    private synchronized void doStart(PluginCall call) {
        useAi = call.getBoolean("ai", true);
        if (!running) {
            try { open(); } catch (Exception e) { closeRec(); call.reject("Không mở được micro: " + e.getMessage()); return; }
            running = true;
            th = new Thread(this::loop, "gz-audio"); th.start();
        }
        if (useAi) startAi();
        call.resolve(info());
    }

    private JSObject info() {
        JSObject o = new JSObject();
        o.put("sr", sr); o.put("hop", hop); o.put("source", source); o.put("ai", aiState);
        GzPitchModel m = model;
        try { o.put("apk", getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0).versionName); } catch (Exception ignored) {}
        if (m != null) { o.put("backend", m.backend); o.put("cpuMs", m.cpuMs); o.put("gpuMs", m.gpuMs); o.put("gpuNote", m.gpuNote); }
        return o;
    }

    @PluginMethod
    public void stop(PluginCall call) { stopAll(); call.resolve(); }

    @PluginMethod
    public void setAi(PluginCall call) {
        useAi = call.getBoolean("on", true);
        if (useAi && running) startAi();
        call.resolve(info());
    }

    @PluginMethod
    public void status(PluginCall call) { JSObject o = info(); o.put("running", running); o.put("bpMs", bpMs); call.resolve(o); }

    @Override
    protected void handleOnDestroy() { stopAll(); }

    private void open() {
        AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
        int want = 48000;
        try { String p = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE); if (p != null) want = Integer.parseInt(p); } catch (Exception ignored) {}
        boolean unproc = "true".equals(am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED));
        int[] sources = unproc
            ? new int[]{ MediaRecorder.AudioSource.UNPROCESSED, MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC }
            : new int[]{ MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC };
        int[] rates = want == 48000 ? new int[]{ 48000, 44100 } : new int[]{ want, 48000, 44100 };
        RuntimeException last = null;
        for (int src : sources) for (int rate : rates) {
            try {
                int min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT);
                if (min <= 0) continue;
                AudioRecord r = new AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, Math.max(min, 4096 * 4));
                if (r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); continue; }
                r.startRecording();
                if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { r.release(); continue; }
                rec = r; sr = rate; hop = Math.max(64, rate / 200);
                source = src == MediaRecorder.AudioSource.UNPROCESSED ? "unprocessed" : src == MediaRecorder.AudioSource.VOICE_RECOGNITION ? "voice_recognition" : "mic";
                hist = new float[sr * 2 + sr / 2]; histPos = 0; tsFrame = -1;
                dsp = new GzDsp(sr, 50, new GzDsp.Listener() {
                    @Override public void onOnset(long sample, float strength) { sendOnset(sample, strength); }
                    @Override public void onFrame(long sample, GzDsp.Frame f) { sendFrame(sample, f); }
                });
                return;
            } catch (RuntimeException e) { last = e; }
        }
        throw last != null ? last : new IllegalStateException("AudioRecord");
    }

    private long captureNs(long sample) {
        if (tsFrame >= 0) return tsNano + (long) ((sample - tsFrame) * 1e9 / sr);
        return fbNano + (long) ((sample - fbFrame) * 1e9 / sr);
    }

    private void loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        float[] buf = new float[hop];
        long total = 0;
        while (running) {
            AudioRecord r = rec;
            if (r == null) break;
            int n = r.read(buf, 0, hop, AudioRecord.READ_BLOCKING);
            if (n <= 0) { if (n < 0) break; continue; }
            total += n;
            if (r.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS) { tsFrame = ts.framePosition; tsNano = ts.nanoTime; }
            fbFrame = total; fbNano = System.nanoTime() - 10_000_000L; // fallback: assume ~10 ms input latency
            float pk = 0;
            synchronized (histLock) {
                int L = hist.length;
                for (int i = 0; i < n; i++) { hist[(int) (histPos % L)] = buf[i]; histPos++; pk = Math.max(pk, Math.abs(buf[i])); }
            }
            if (pk > 0.03f) loudUntil = System.nanoTime() + 2_500_000_000L;
            dsp.push(buf, n);
        }
    }

    private void sendOnset(long sample, float str) {
        long due = System.nanoTime() + 280_000_000L;
        if (aiDue == Long.MAX_VALUE || due < aiDue) aiDue = due;
        if (!hasListeners("onset")) return;
        JSObject o = new JSObject();
        o.put("ns", captureNs(sample)); o.put("now", System.nanoTime()); o.put("str", Math.round(str));
        notifyListeners("onset", o);
    }

    private static double r4(double v) { return Math.round(v * 10000) / 10000.0; }

    private void sendFrame(long sample, GzDsp.Frame f) {
        if (!hasListeners("frame")) return;
        try { sendFrameJson(sample, f); } catch (org.json.JSONException ignored) {} // put(double) only throws for NaN/Infinity
    }

    private void sendFrameJson(long sample, GzDsp.Frame f) throws org.json.JSONException {
        JSObject o = new JSObject();
        o.put("ns", captureNs(sample)); o.put("now", System.nanoTime());
        o.put("rms", r4(f.rms));
        if (f.pitch > 0 && !Float.isNaN(f.pitch) && !Float.isInfinite(f.pitch)) { o.put("p", Math.round(f.pitch * 100) / 100.0); o.put("c", r4(f.clarity)); }
        if (f.peakF.length > 0) {
            JSArray a = new JSArray();
            for (int i = 0; i < f.peakF.length; i++) { a.put(Math.round(f.peakF[i] * 100) / 100.0); a.put(Math.round(f.peakV[i] * 10) / 10.0); }
            o.put("pk", a);
        }
        float[] bp = bpPending;
        if (bp != null) {
            bpPending = null;
            JSArray a = new JSArray();
            for (int k = 0; k < bp.length; k++) if (bp[k] >= 0.1f) { a.put(GzPitchModel.LOW_MIDI + k); a.put(Math.round(bp[k] * 100) / 100.0); }
            o.put("bp", a); o.put("bpNs", bpNs); o.put("bpMs", bpMs);
            GzPitchModel m = model;
            if (m != null) { o.put("be", m.backend); o.put("cpuMs", m.cpuMs); o.put("gpuMs", m.gpuMs); o.put("gpuNote", m.gpuNote); }
        }
        notifyListeners("frame", o);
    }

    private synchronized void startAi() {
        if (aiTh != null && aiTh.isAlive()) return;
        aiTh = new Thread(this::aiLoop, "gz-ai"); aiTh.start();
    }

    private void aiLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        try {
            if (model != null) { model.close(); model = null; } // the GPU delegate is tied to the thread that made it
            aiState = "loading";
            model = new GzPitchModel(getContext());
            aiState = "on";
        } catch (Throwable e) { aiState = "error: " + e.getClass().getSimpleName(); return; }
        GzResample rs = null; int rsRate = 0;
        float[] src = null, x = null;
        while (running && useAi) {
            try { Thread.sleep(10); } catch (InterruptedException e) { break; }
            long now = System.nanoTime();
            boolean strum = now >= aiDue, refresh = now < loudUntil && now - aiLast > 1_000_000_000L;
            if (!strum && !refresh) continue; // nothing new to hear: save the battery
            aiDue = Long.MAX_VALUE; aiLast = now;
            if (rs == null || rsRate != sr) { rsRate = sr; rs = new GzResample(sr, GzPitchModel.SR); }
            if (x == null || x.length != model.nIn) x = new float[model.nIn];
            int need = (int) Math.ceil(model.nIn * sr / (double) GzPitchModel.SR) + 20;
            if (src == null || src.length != need) src = new float[need];
            long end;
            synchronized (histLock) {
                int L = hist.length; end = histPos;
                for (int i = 0; i < need; i++) { long k = end - need + i; src[i] = k < 0 ? 0 : hist[(int) (k % L)]; }
            }
            rs.run(src, x);
            long t0 = System.nanoTime();
            try {
                float[] sal = model.run(x);
                bpMs = (int) ((System.nanoTime() - t0) / 1_000_000L);
                bpNs = captureNs(end);
                bpPending = sal;
            } catch (Throwable e) { aiState = "error: " + e.getClass().getSimpleName(); return; }
        }
    }

    private void closeRec() {
        AudioRecord r = rec; rec = null;
        if (r != null) { try { r.stop(); } catch (Exception ignored) {} r.release(); }
    }

    private synchronized void stopAll() {
        running = false;
        closeRec();
        try { if (th != null) th.join(300); } catch (InterruptedException ignored) {}
        th = null;
    }
}
