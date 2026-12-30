package com.aod.landscape;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;

/** Reports whether something is covering the phone (pocket, face down). No-op without a sensor. */
final class Proximity implements SensorEventListener {
    interface Listener {
        void onCovered(boolean covered);
    }

    private final SensorManager manager;
    private final Sensor sensor;
    private Listener listener;

    Proximity(Context c) {
        manager = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        Sensor wake = manager == null ? null : manager.getDefaultSensor(Sensor.TYPE_PROXIMITY, true);
        sensor = wake != null || manager == null ? wake : manager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
    }

    boolean start(Listener l, Handler handler) {
        stop();
        if (sensor == null) return false;
        listener = l;
        return manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, handler);
    }

    void stop() {
        if (listener != null) manager.unregisterListener(this);
        listener = null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        Listener l = listener;
        if (l != null) l.onCovered(event.values[0] < Math.min(sensor.getMaximumRange(), 5f));
    }

    @Override
    public void onAccuracyChanged(Sensor s, int accuracy) {}
}
