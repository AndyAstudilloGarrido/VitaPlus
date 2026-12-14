package com.example.vita.utils;

import android.app.AlertDialog;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.CountDownTimer;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.LayoutInflater;
import android.widget.TextView;

import com.example.vita.R;
import com.example.vita.data.FirebaseManager;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;

public class FallDetectorManager implements SensorEventListener {

    public interface FallListener {
        void onFallDetected();
    }

    private final Context context;
    private final String linkedCode;
    private final FallListener listener;
    private SensorManager sensorManager;
    private Sensor accelerometer;

    private boolean impactDetected = false;
    private long impactTimestamp = 0;
    private boolean isAlertDialogShowing = false;
    private CountDownTimer countDownTimer;
    private Ringtone alarmRingtone;
    private Vibrator vibrator;
    private TextToSpeech tts;

    public FallDetectorManager(Context context, String linkedCode, FallListener listener) {
        this.context = context;
        this.linkedCode = linkedCode;
        this.listener = listener;
        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);

        tts = new TextToSpeech(context, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.getDefault());
            }
        });

        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
    }

    public void startListening() {
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    public void triggerDemo() {
        showFallAlertDialog();
    }

    public void stopListening() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        stopAlarm();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            // Magnitude in G units
            float g = (float) Math.sqrt(x * x + y * y + z * z) / 9.81f;

            if (g > 2.8f) {
                // High impact detected
                impactDetected = true;
                impactTimestamp = System.currentTimeMillis();
            } else if (impactDetected && (System.currentTimeMillis() - impactTimestamp > 2000)) {
                // 2 seconds passed after impact -> verify repose
                if (g < 1.3f && g > 0.7f) {
                    // Repose detected after impact -> Possible fall!
                    impactDetected = false;
                    if (!isAlertDialogShowing) {
                        showFallAlertDialog();
                    }
                } else {
                    impactDetected = false;
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void showFallAlertDialog() {
        isAlertDialogSaving(true);
        playAlarm();

        if (tts != null) {
            tts.speak("¿Te caíste? Presiona el botón verde si estás bien, o avisaré a tu cuidador", TextToSpeech.QUEUE_FLUSH, null, "FallTTS");
        }

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(context);
        android.view.View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_fall_alert, null);
        TextView tvCountdown = dialogView.findViewById(R.id.tvCountdown);
        MaterialButton btnImOkay = dialogView.findViewById(R.id.btnImOkay);

        AlertDialog dialog = builder.setView(dialogView)
                .setCancelable(false)
                .create();

        countDownTimer = new CountDownTimer(10000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secs = (int) (millisUntilFinished / 1000);
                tvCountdown.setText("Enviando alerta en " + secs + " segundos...");
            }

            @Override
            public void onFinish() {
                stopAlarm();
                isAlertDialogShowing = false;
                dialog.dismiss();
                // Trigger Emergency SOS in Firebase
                FirebaseManager.triggerEmergency(linkedCode);
                if (listener != null) {
                    listener.onFallDetected();
                }
            }
        }.start();

        btnImOkay.setOnClickListener(v -> {
            if (countDownTimer != null) {
                countDownTimer.cancel();
            }
            stopAlarm();
            isAlertDialogShowing = false;
            dialog.dismiss();
        });

        dialog.show();
    }

    private void isAlertDialogSaving(boolean showing) {
        this.isAlertDialogShowing = showing;
    }

    private void playAlarm() {
        try {
            if (alarmRingtone == null) {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                alarmRingtone = RingtoneManager.getRingtone(context, uri);
            }
            if (alarmRingtone != null && !alarmRingtone.isPlaying()) {
                alarmRingtone.play();
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(new long[]{0, 500, 500, 500}, 0);
            }
        } catch (Exception ignored) {}
    }

    private void stopAlarm() {
        try {
            if (alarmRingtone != null && alarmRingtone.isPlaying()) {
                alarmRingtone.stop();
            }
            if (vibrator != null) {
                vibrator.cancel();
            }
        } catch (Exception ignored) {}
    }
}
