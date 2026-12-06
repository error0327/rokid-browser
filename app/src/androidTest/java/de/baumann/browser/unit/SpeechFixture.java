package de.baumann.browser.unit;

import android.content.Context;
import android.os.SystemClock;

import java.util.Arrays;

public final class SpeechFixture {
    private static final int SAMPLE_RATE = 16_000;

    private SpeechFixture() {}

    public static OfflineVoiceSearch createRecorder(Context context, short[] speech) {
        return new OfflineVoiceSearch(context, new OfflineVoiceSearch.PcmInput() {
            private long startTime = -1;
            private int position;

            @Override
            public int read(short[] samples, int offset, int count) {
                long now = SystemClock.elapsedRealtime();
                if (startTime < 0) startTime = now;
                long available = (now - startTime) * SAMPLE_RATE / 1000 - position;
                if (available < count) return 0;

                int copied = Math.max(0, Math.min(count, speech.length - position));
                if (copied > 0) System.arraycopy(speech, position, samples, offset, copied);
                Arrays.fill(samples, offset + copied, offset + count, (short) 0);
                position += count;
                return count;
            }
        });
    }
}
