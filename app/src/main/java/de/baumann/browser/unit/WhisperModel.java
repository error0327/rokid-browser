package de.baumann.browser.unit;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongConsumer;

import de.baumann.browser.R;

/** Downloads the pinned English dictation model and publishes it after verification. */
public final class WhisperModel {
    public enum Variant {
        FAST(R.string.rokid_voice_model_fast, R.string.rokid_voice_model_base, "ggml-base.en-q8_0.bin",
                "0b364b566045a405be7225ee1e415a073e04da77", 81_781_811,
                "a4d4a0768075e13cfd7e19df3ae2dbc4a68d37d36a7dad45e8410c9a34f8c87e"),
        SMALL(R.string.rokid_voice_model_small_choice, R.string.rokid_voice_model_small, "ggml-small.en-q5_1.bin",
                "5359861c739e955e79d9a303bcbc70fb988958b1", 190_098_681,
                "bfdff4894dcb76bbf647d56263ea2a96645423f1669176f4844a1bf8e478ad30"),
        TURBO(R.string.rokid_voice_model_turbo, R.string.rokid_voice_model_turbo_name, "ggml-large-v3-turbo-q5_0.bin",
                "98aa99a0a9db05ae2342309f5096248665f7cba3", 574_041_195,
                "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2");

        public final int label;
        public final int modelName;
        final String filename;
        final String url;
        final long sizeBytes;
        final String digest;

        Variant(int label, int modelName, String filename, String revision, long sizeBytes, String digest) {
            this.label = label;
            this.modelName = modelName;
            this.filename = filename;
            this.url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/" + revision + "/" + filename + "?download=true";
            this.sizeBytes = sizeBytes;
            this.digest = digest;
        }
    }

    private static final String PREFERENCE = "glasses_voice_model";
    private static final ReentrantLock DOWNLOAD_LOCK = new ReentrantLock();
    private static final int BUFFER_SIZE = 128 * 1024;

    private final File model;
    private final File partial;
    private final Variant variant;

    WhisperModel(Context context, Variant variant) {
        this.variant = variant;
        File storage = context.getNoBackupFilesDir();
        model = new File(storage, variant.filename);
        partial = new File(storage, variant.filename + ".part");
    }

    public static Variant selected(SharedPreferences preferences) {
        return switch (preferences.getString(PREFERENCE, "")) {
            case "SMALL" -> Variant.SMALL;
            case "TURBO" -> Variant.TURBO;
            default -> Variant.FAST;
        };
    }

    public static void select(SharedPreferences preferences, Variant variant) {
        preferences.edit().putString(PREFERENCE, variant.name()).apply();
    }

    public static boolean isDownloaded(Context context, Variant variant) {
        return new WhisperModel(context, variant).installed() != null;
    }

    public static boolean hasPartial(Context context, Variant variant) {
        return new WhisperModel(context, variant).partial.length() > 0;
    }

    void delete() throws IOException, InterruptedException {
        DOWNLOAD_LOCK.lockInterruptibly();
        try {
            Files.deleteIfExists(partial.toPath());
            Files.deleteIfExists(model.toPath());
        } finally {
            DOWNLOAD_LOCK.unlock();
        }
    }

    public static String status(Context context, Variant variant, boolean selected, boolean loaded) {
        WhisperModel model = new WhisperModel(context, variant);
        boolean saved = model.installed() != null;
        if (selected && saved && loaded) return context.getString(R.string.rokid_model_active);
        long bytes = model.partial.length();
        String state = saved ? context.getString(R.string.rokid_model_saved)
                : bytes > 0 ? context.getString(R.string.rokid_model_partial, 100 * bytes / variant.sizeBytes)
                : context.getString(R.string.rokid_model_missing);
        return selected ? context.getString(R.string.rokid_model_selected, state) : state;
    }

    File installed() {
        // Only a verified file is ever published at this path.
        return model.isFile() && model.length() == variant.sizeBytes ? model : null;
    }

    File prepare(LongConsumer reportBytes) throws IOException, InterruptedException {
        DOWNLOAD_LOCK.lockInterruptibly();
        try {
            File installed = installed();
            if (installed != null) return installed;

            long received = partial.length();
            if (received > variant.sizeBytes) {
                Files.delete(partial.toPath());
                received = 0;
            }
            reportBytes.accept(received);
            if (received < variant.sizeBytes) download(received, reportBytes);
            if (!variant.digest.equals(sha256(partial))) {
                Files.delete(partial.toPath());
                throw new IOException("Model checksum mismatch");
            }
            throwIfInterrupted();
            Files.move(partial.toPath(), model.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            return model;
        } finally {
            DOWNLOAD_LOCK.unlock();
        }
    }

    private void download(long offset, LongConsumer reportBytes) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(variant.url).openConnection();
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(15_000);
        connection.setRequestProperty("Accept-Encoding", "identity");
        if (offset > 0) connection.setRequestProperty("Range", "bytes=" + offset + "-");
        try {
            int response = connection.getResponseCode();
            if (response == HttpURLConnection.HTTP_OK) {
                offset = 0;
                reportBytes.accept(0);
            } else if (response != HttpURLConnection.HTTP_PARTIAL || offset == 0
                    || !("bytes " + offset + "-" + (variant.sizeBytes - 1) + "/" + variant.sizeBytes)
                    .equals(connection.getHeaderField("Content-Range"))) {
                throw new IOException("Model server response: " + response);
            }
            try (InputStream input = connection.getInputStream();
                    FileOutputStream output = new FileOutputStream(partial, offset > 0)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                long received = offset;
                long percent = received * 100 / variant.sizeBytes;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    throwIfInterrupted();
                    received += count;
                    if (received > variant.sizeBytes) throw new IOException("Model download exceeded its expected size");
                    output.write(buffer, 0, count);
                    long nextPercent = received * 100 / variant.sizeBytes;
                    if (nextPercent != percent) {
                        percent = nextPercent;
                        reportBytes.accept(received);
                    }
                }
                if (received != variant.sizeBytes) throw new IOException("Incomplete model download");
                output.getFD().sync();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String sha256(File file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) {
                throwIfInterrupted();
                digest.update(buffer, 0, count);
            }
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hex.append(Character.forDigit((value >>> 4) & 15, 16));
            hex.append(Character.forDigit(value & 15, 16));
        }
        return hex.toString();
    }

    private static void throwIfInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Model download canceled");
    }
}
