package de.baumann.browser.unit;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Records one utterance and returns its transcript on the main thread. */
public final class OfflineVoiceSearch implements AutoCloseable {
    private static final int SAMPLE_RATE = 16_000;
    private static final int FRAME = SAMPLE_RATE / 50;
    private static final int MAX_SAMPLES = 30 * SAMPLE_RATE;
    private static final long END_OF_SPEECH_MS = 650;
    private static final int CONFIRM_SPEECH_FRAMES = 4;
    private static final int PREROLL_FRAMES = 24;
    private static final double MIN_SPEECH_RMS = 24;
    private static final int TARGET_PEAK = 16_384;
    private static final double MAX_GAIN = 64;

    public interface DownloadListener {
        void onModelProgress(long downloadedBytes, long totalBytes);
        void onModelError();
    }

    public interface Listener extends DownloadListener {
        void onListening(boolean usingSavedModel);
        void onTranscribing();
        void onResult(String transcript);
        void onError();
    }

    interface PcmInput {
        int read(short[] samples, int offset, int count);
    }

    private final Context context;
    private final PcmInput input;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Future<?> work;
    private Future<?> warming;
    private int generation;
    // The model and its inference state belong to the worker thread.
    private long modelHandle;
    private volatile File loadedModel;

    public boolean isLoaded(WhisperModel.Variant variant) {
        File loaded = loadedModel;
        return loaded != null && loaded.getName().equals(variant.filename);
    }

    public OfflineVoiceSearch(Context context) {
        this(context, null);
    }

    OfflineVoiceSearch(Context context, PcmInput input) {
        this.context = context.getApplicationContext();
        this.input = input;
    }

    /** Refresh a visible picker after pending work finishes on the model thread. */
    public void afterPendingWork(Runnable refresh) {
        executor.execute(() -> main.post(refresh));
    }

    public void warm(WhisperModel.Variant variant) {
        warming = executor.submit(() -> {
            File weights = new WhisperModel(context, variant).installed();
            if (weights == null) return;
            try {
                loadModel(weights);
                Log.i("LensSpeech", "Model ready before microphone use");
            } catch (RuntimeException | LinkageError failure) {
                Log.w("LensSpeech", "Could not warm the saved voice model", failure);
            }
        });
    }

    /** Fetch exactly the requested variant, without opening the microphone or using fallback weights. */
    public void download(WhisperModel.Variant variant, DownloadListener listener, Runnable complete) {
        cancel();
        int request = generation;
        work = executor.submit(() -> {
            try {
                prepareExact(variant, request, listener);
                publish(request, complete);
            } catch (InterruptedException canceled) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException failure) {
                publish(request, listener::onModelError);
            }
        });
    }

    public void delete(WhisperModel.Variant variant, java.util.function.Consumer<Boolean> complete) {
        cancel();
        int request = generation;
        work = executor.submit(() -> {
            try {
                if (isLoaded(variant)) releaseModel();
                new WhisperModel(context, variant).delete();
                publish(request, () -> complete.accept(true));
            } catch (InterruptedException canceled) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException failure) {
                publish(request, () -> complete.accept(false));
            }
        });
    }

    public void start(WhisperModel.Variant variant, int timeoutSeconds, Listener listener) {
        cancel();
        int request = generation;
        work = executor.submit(() -> {
            short[] pcm = null;
            try {
                File weights = prepareModel(variant, request, listener);
                if (Thread.currentThread().isInterrupted()) return;
                loadModel(weights);
                if (Thread.currentThread().isInterrupted()) return;
                boolean fallback = !weights.getName().equals(variant.filename);
                Runnable listening = () -> publish(request, () -> listener.onListening(fallback));
                if (input == null) {
                    pcm = record(timeoutSeconds, listening);
                } else {
                    listening.run();
                    pcm = readUtterance(input, timeoutSeconds);
                }
                if (Thread.currentThread().isInterrupted()) return;
                String transcript = "";
                if (pcm.length > 0) {
                    publish(request, listener::onTranscribing);
                    amplifyQuietSpeech(pcm);
                    long started = SystemClock.elapsedRealtime();
                    transcript = cleanTranscript(new String(decode(modelHandle, pcm), StandardCharsets.UTF_8));
                    Log.i("LensSpeech", "Decoded " + pcm.length / (SAMPLE_RATE / 1000) + " ms of audio in "
                            + (SystemClock.elapsedRealtime() - started) + " ms");
                }
                String result = transcript;
                publish(request, () -> listener.onResult(result));
            } catch (InterruptedException canceled) {
                Thread.currentThread().interrupt();
            } catch (IOException failure) {
                if (!Thread.currentThread().isInterrupted()) {
                    Log.w("LensSpeech", "Could not prepare " + variant.filename + ": " + failure.getMessage());
                    publish(request, listener::onModelError);
                }
            } catch (RuntimeException | LinkageError failure) {
                if (!Thread.currentThread().isInterrupted()) publish(request, listener::onError);
            } finally {
                if (pcm != null) Arrays.fill(pcm, (short) 0);
            }
        });
    }

    private File prepareExact(WhisperModel.Variant variant, int request, DownloadListener listener)
            throws IOException, InterruptedException {
        return new WhisperModel(context, variant).prepare(bytes -> publish(request,
                () -> listener.onModelProgress(bytes, variant.sizeBytes)));
    }

    private File prepareModel(WhisperModel.Variant variant, int request, Listener listener)
            throws IOException, InterruptedException {
        try {
            return prepareExact(variant, request, listener);
        } catch (IOException failure) {
            // Upgrades can still dictate offline using previously verified weights.
            if (variant == WhisperModel.Variant.FAST && !Thread.currentThread().isInterrupted()) {
                File small = new WhisperModel(context, WhisperModel.Variant.SMALL).installed();
                if (small != null) return small;
                File turbo = new WhisperModel(context, WhisperModel.Variant.TURBO).installed();
                if (turbo != null) return turbo;
            }
            throw failure;
        }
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

    public void stop() {
        cancel();
        if (warming != null) warming.cancel(true);
        warming = null;
        executor.execute(this::releaseModel);
    }

    @Override
    public void close() {
        stop();
        executor.shutdown();
    }

    private void loadModel(File weights) {
        if (weights.equals(loadedModel)) {
            Log.i("LensSpeech", "Reusing " + weights.getName());
            return;
        }
        releaseModel();
        System.loadLibrary("lens_speech");
        long started = SystemClock.elapsedRealtime();
        modelHandle = openModel(weights.getAbsolutePath(), context.getApplicationInfo().nativeLibraryDir);
        if (modelHandle == 0) throw new IllegalStateException("Could not load dictation model");
        loadedModel = weights;
        Log.i("LensSpeech", "Loaded " + weights.getName() + " in " + (SystemClock.elapsedRealtime() - started) + " ms");
    }

    private void releaseModel() {
        if (modelHandle != 0) closeModel(modelHandle);
        modelHandle = 0;
        loadedModel = null;
    }

    static String cleanTranscript(String raw) {
        String text = raw.trim().replaceAll("\\s+", " ");
        String[] words = text.split(" ");
        if (words.length < 9) return text;
        String[] normalized = Arrays.stream(words)
                .map(word -> word.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""))
                .toArray(String[]::new);
        // Trim a repeated phrase at the end, while preserving deliberate short repetitions.
        for (int start = 0; start <= words.length - 9; start++) {
            for (int length = 3; length <= (words.length - start) / 3; length++) {
                int next = start + length;
                while (next < words.length && normalized[next].equals(normalized[start + (next - start) % length])) {
                    next++;
                }
                if (next == words.length) return String.join(" ", Arrays.copyOf(words, start + length));
            }
        }
        return text;
    }

    private static native long openModel(String modelPath, String libraryDir);
    private static native void closeModel(long handle);
    private static native byte[] decode(long handle, short[] samples);

    private static short[] record(int timeoutSeconds, Runnable listening) {
        try {
            return record(MediaRecorder.AudioSource.MIC, timeoutSeconds, listening);
        } catch (IllegalStateException | IllegalArgumentException unavailable) {
            if (Thread.currentThread().isInterrupted()) return new short[0];
            return record(MediaRecorder.AudioSource.VOICE_RECOGNITION, timeoutSeconds, listening);
        }
    }

    // The activity requests microphone permission before calling start().
    @SuppressLint("MissingPermission")
    private static short[] record(int source, int timeoutSeconds, Runnable listening) {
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
            listening.run();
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
                        firstSpeech = Math.max(0, inspected - PREROLL_FRAMES * FRAME);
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
