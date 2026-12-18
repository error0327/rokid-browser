package de.baumann.browser.view;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;

/** Shared mapping from the glasses' gyro to fractions of the active surface. */
final class HeadMotion implements SensorEventListener {
    interface Target { void move(float dx, float dy); }

    private final View owner;
    private final SensorManager sensors;
    private final Target target;
    private long lastSample;
    private boolean listening;

    HeadMotion(View owner, Target target) {
        this.owner = owner;
        this.target = target;
        sensors = owner.getContext().getSystemService(SensorManager.class);
    }

    boolean start() {
        if (listening) return true;
        Sensor gyro = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        lastSample = 0;
        listening = gyro != null && sensors.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
        return listening;
    }

    void stop() {
        if (listening) sensors.unregisterListener(this);
        listening = false;
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (!listening || !owner.hasWindowFocus()) {
            lastSample = 0;
            return;
        }
        sample(event.timestamp, event.values[0], event.values[1]);
    }

    void sample(long timestamp, float pitch, float yaw) {
        long elapsed = timestamp - lastSample;
        lastSample = timestamp;
        if (elapsed <= 0 || elapsed > 100_000_000L) return;
        float seconds = elapsed / 1_000_000_000f;
        // Android axes point to the wearer's right (+X) and up (+Y).
        float dx = Math.abs(yaw) <= .015f ? 0 : -yaw * seconds * 1.5f;
        float dy = Math.abs(pitch) <= .015f ? 0 : -pitch * seconds * 2f;
        if (dx != 0 || dy != 0) target.move(dx, dy);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
