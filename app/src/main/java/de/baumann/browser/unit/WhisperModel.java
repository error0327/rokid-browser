package de.baumann.browser.unit;

import android.content.Context;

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

/** Downloads the pinned English dictation model and publishes it after verification. */
final class WhisperModel {
    static final long SIZE_BYTES = 574_041_195;
    private static final String NAME = "ggml-large-v3-turbo-q5_0.bin";
    private static final String URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/"
            + "98aa99a0a9db05ae2342309f5096248665f7cba3/" + NAME + "?download=true";
    private static final String SHA256 = "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2";
    private static final ReentrantLock DOWNLOAD_LOCK = new ReentrantLock();
    private static final int BUFFER_SIZE = 128 * 1024;

    private final File model;
    private final File partial;

    WhisperModel(Context context) {
        File storage = context.getNoBackupFilesDir();
        model = new File(storage, NAME);
        partial = new File(storage, NAME + ".part");
    }

    File prepare(LongConsumer reportBytes) throws IOException, InterruptedException {
        DOWNLOAD_LOCK.lockInterruptibly();
        try {
            // Only a verified file is ever published at this path.
            if (model.isFile() && model.length() == SIZE_BYTES) return model;

            long received = partial.length();
            if (received > SIZE_BYTES) {
                Files.delete(partial.toPath());
                received = 0;
            }
            reportBytes.accept(received);
            if (received < SIZE_BYTES) download(received, reportBytes);
            if (!SHA256.equals(sha256(partial))) {
                Files.delete(partial.toPath());
                throw new IOException("Model checksum mismatch");
            }
            Files.move(partial.toPath(), model.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            return model;
        } finally {
            DOWNLOAD_LOCK.unlock();
        }
    }

    private void download(long offset, LongConsumer reportBytes) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(URL).openConnection();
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
                    || !("bytes " + offset + "-" + (SIZE_BYTES - 1) + "/" + SIZE_BYTES)
                    .equals(connection.getHeaderField("Content-Range"))) {
                throw new IOException("Model server response: " + response);
            }
            try (InputStream input = connection.getInputStream();
                    FileOutputStream output = new FileOutputStream(partial, offset > 0)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                long received = offset;
                long percent = received * 100 / SIZE_BYTES;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    throwIfInterrupted();
                    received += count;
                    if (received > SIZE_BYTES) throw new IOException("Model download exceeded its expected size");
                    output.write(buffer, 0, count);
                    long nextPercent = received * 100 / SIZE_BYTES;
                    if (nextPercent != percent) {
                        percent = nextPercent;
                        reportBytes.accept(received);
                    }
                }
                if (received != SIZE_BYTES) throw new IOException("Incomplete model download");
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
