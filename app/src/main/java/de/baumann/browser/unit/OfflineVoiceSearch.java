package de.baumann.browser.unit;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Records one utterance and returns its transcript on the main thread. */
public final class OfflineVoiceSearch implements AutoCloseable {
    private static final int SAMPLE_RATE = 16_000;
    private static final int FRAME = SAMPLE_RATE / 50;
    private static final int MAX_SAMPLES = 30 * SAMPLE_RATE;
    private static final long END_OF_SPEECH_MS = 1_500;
    private static final int CONFIRM_SPEECH_FRAMES = 4;
    private static final double MIN_SPEECH_RMS = 24;
    private static final int TARGET_PEAK = 16_384;
    private static final double MAX_GAIN = 64;

    public interface Listener {
        void onModelProgress(long downloadedBytes, long totalBytes);
        void onModelError();
        void onListening();
        void onTranscribing();
        void onResult(String transcript);
        void onError();
    }

    interface PcmInput {
        int read(short[] samples, int offset, int count);
    }

    private final WhisperModel model;
    private final PcmInput input;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Future<?> work;
    private int generation;

    public OfflineVoiceSearch(Context context) {
        this(context, null);
    }

    OfflineVoiceSearch(Context context, PcmInput input) {
        model = new WhisperModel(context.getApplicationContext());
        this.input = input;
    }

    public void start(int timeoutSeconds, Listener listener) {
        cancel();
        int request = generation;
        work = executor.submit(() -> {
            short[] pcm = null;
            try {
                File weights = model.prepare(bytes -> publish(request,
                        () -> listener.onModelProgress(bytes, WhisperModel.SIZE_BYTES)));
                if (Thread.currentThread().isInterrupted()) return;
                publish(request, listener::onListening);
                pcm = input == null ? record(timeoutSeconds) : readUtterance(input, timeoutSeconds);
                if (Thread.currentThread().isInterrupted()) return;
                String transcript = "";
                if (pcm.length > 0) {
                    publish(request, listener::onTranscribing);
                    amplifyQuietSpeech(pcm);
                    transcript = transcribe(weights, pcm);
                }
                String result = transcript;
                publish(request, () -> listener.onResult(result));
            } catch (InterruptedException canceled) {
                Thread.currentThread().interrupt();
            } catch (IOException failure) {
                if (!Thread.currentThread().isInterrupted()) publish(request, listener::onModelError);
            } catch (RuntimeException | LinkageError failure) {
                if (!Thread.currentThread().isInterrupted()) publish(request, listener::onError);
            } finally {
                if (pcm != null) Arrays.fill(pcm, (short) 0);
            }
        });
    }

    private void publish(int request, Runnable task) {
        main.post(() -> {
            if (request == generation) task.run();
        });
    }

    public void cancel() {
        generation++;
        if (work != null) work.cancel(true);
        work = null;
    }

    @Override
    public void close() {
        cancel();
        executor.shutdownNow();
    }

    private static String transcribe(File weights, short[] samples) {
        System.loadLibrary("lens_speech");
        byte[] text = decode(weights.getAbsolutePath(), samples);
        return new String(text, StandardCharsets.UTF_8).trim().replaceAll("\\s+", " ");
    }

    private static native byte[] decode(String modelPath, short[] samples);

    private static short[] record(int timeoutSeconds) {
        try {
            return record(MediaRecorder.AudioSource.MIC, timeoutSeconds);
        } catch (IllegalStateException | IllegalArgumentException unavailable) {
            if (Thread.currentThread().isInterrupted()) return new short[0];
            return record(MediaRecorder.AudioSource.VOICE_RECOGNITION, timeoutSeconds);
        }
    }

    // The activity requests microphone permission before calling start().
    @SuppressLint("MissingPermission")
    private static short[] record(int source, int timeoutSeconds) {
        final int channel = AudioFormat.CHANNEL_IN_MONO;
        final int encoding = AudioFormat.ENCODING_PCM_16BIT;
        int minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, channel, encoding);
        if (minimum <= 0) throw new IllegalStateException("Audio format unsupported");
        AudioRecord recorder = new AudioRecord(source,
                SAMPLE_RATE, channel, encoding, Math.max(minimum, FRAME * 10 * Short.BYTES));
        try {
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IllegalStateException("Microphone unavailable");
            }
            recorder.startRecording();
            if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IllegalStateException("Microphone did not start");
            }
            return readUtterance((audio, offset, count) ->
                    recorder.read(audio, offset, count, AudioRecord.READ_NON_BLOCKING), timeoutSeconds);
        } finally {
            try {
                if (recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) recorder.stop();
            } finally {
                recorder.release();
            }
        }
    }

    private static short[] readUtterance(PcmInput input, int timeoutSeconds) {
        // Allow the full speaking window even when speech starts near the end of the wait.
        short[] audio = new short[2 * timeoutSeconds * SAMPLE_RATE];
        try {
            return detectUtterance(input, audio, timeoutSeconds * 1_000L);
        } finally {
            Arrays.fill(audio, (short) 0);
        }
    }

    private static short[] detectUtterance(PcmInput input, short[] audio, long timeoutMs) {
        long deadline = SystemClock.elapsedRealtime() + timeoutMs;
        long lastSpeech = 0;
        int total = 0;
        int inspected = 0;
        int firstSpeech = -1;
        int lastSpeechSample = 0;
        int loudFrames = 0;
        double ambient = 0;
        while (!Thread.currentThread().isInterrupted() && total < audio.length) {
            long now = SystemClock.elapsedRealtime();
            if (now >= deadline
                    || (firstSpeech >= 0 && now - lastSpeech >= END_OF_SPEECH_MS)) break;

            int read = input.read(audio, total, Math.min(FRAME, audio.length - total));
            if (read < 0) throw new IllegalStateException("Microphone read failed");
            if (read == 0) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
                continue;
            }
            total += read;
            while (total - inspected >= FRAME) {
                double rms = rms(audio, inspected);
                if (rms >= Math.max(MIN_SPEECH_RMS, ambient * 2.5)) {
                    loudFrames++;
                    if (firstSpeech < 0 && loudFrames >= CONFIRM_SPEECH_FRAMES) {
                        firstSpeech = Math.max(0, inspected - 10 * FRAME);
                        deadline = now + timeoutMs;
                    }
                    if (firstSpeech >= 0) {
                        lastSpeech = now;
                        lastSpeechSample = inspected + FRAME;
                    }
                } else {
                    loudFrames = 0;
                    if (firstSpeech < 0) ambient = 0.94 * ambient + 0.06 * rms;
                }
                inspected += FRAME;
            }
        }
        if (firstSpeech < 0) return new short[0];
        int end = Math.min(Math.min(total, lastSpeechSample + SAMPLE_RATE / 4), firstSpeech + MAX_SAMPLES);
        return Arrays.copyOfRange(audio, firstSpeech, end);
    }

    private static void amplifyQuietSpeech(short[] audio) {
        int peak = 0;
        for (short sample : audio) peak = Math.max(peak, Math.abs((int) sample));
        if (peak == 0 || peak >= TARGET_PEAK) return;

        double gain = Math.min(MAX_GAIN, (double) TARGET_PEAK / peak);
        for (int i = 0; i < audio.length; i++) audio[i] = (short) Math.round(audio[i] * gain);
    }

    private static double rms(short[] audio, int start) {
        double sum = 0;
        double squares = 0;
        for (int i = start; i < start + FRAME; i++) {
            double sample = audio[i];
            sum += sample;
            squares += sample * sample;
        }
        double mean = sum / FRAME;
        return Math.sqrt(Math.max(0, squares / FRAME - mean * mean));
    }
}
