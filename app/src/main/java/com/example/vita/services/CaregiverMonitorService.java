package com.example.vita.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.example.vita.R;
import com.example.vita.data.FirebaseManager;
import com.example.vita.ui.CaregiverMainActivity;
import com.google.firebase.database.DataSnapshot;

import java.util.Calendar;

public class CaregiverMonitorService extends Service {

    private static final String CHANNEL_ID = "VitaCaregiverMonitorChannel";
    private static final int NOTIF_ID = 2002;

    private String linkedCode = "";
    private boolean wasSafeZoneAlertShown = false;
    private boolean wasBatteryAlertShown = false;
    private boolean wasInactivityAlertShown = false;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra("linkedCode")) {
            linkedCode = intent.getStringExtra("linkedCode");
        }

        createNotificationChannel();
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("VITA+ Cuidador Activo")
                .setContentText("Monitoreando en segundo plano la seguridad...")
                .setSmallIcon(R.drawable.ic_marker_caregiver)
                .build();

        startForeground(NOTIF_ID, notification);

        if (linkedCode != null && !linkedCode.isEmpty()) {
            startFirebaseMonitoring();
        }

        return START_STICKY;
    }

    private void startFirebaseMonitoring() {
        FirebaseManager.listenToTracking(linkedCode, snapshot -> {
            DataSnapshot seniorSnap = snapshot.child("senior");
            DataSnapshot casaSnap = snapshot.child("casa");

            String seniorName = "Adulto Mayor";
            if (seniorSnap.exists()) {
                String name = seniorSnap.child("name").getValue(String.class);
                if (name != null) seniorName = name;

                Double lat = seniorSnap.child("lat").getValue(Double.class);
                Double lng = seniorSnap.child("lng").getValue(Double.class);
                Long batt = seniorSnap.child("battery").getValue(Long.class);
                Long timestamp = seniorSnap.child("timestamp").getValue(Long.class);

                if (lat != null && lng != null && casaSnap.exists()) {
                    Double cLat = casaSnap.child("lat").getValue(Double.class);
                    Double cLng = casaSnap.child("lng").getValue(Double.class);
                    Long rad = casaSnap.child("radioSeguroMetros").getValue(Long.class);
                    int radius = rad != null ? rad.intValue() : 250;

                    if (cLat != null && cLng != null && cLat != 0.0 && cLng != 0.0) {
                        float[] results = new float[1];
                        Location.distanceBetween(lat, lng, cLat, cLng, results);
                        float distance = results[0];

                        if (distance > radius) {
                            if (!wasSafeZoneAlertShown) {
                                wasSafeZoneAlertShown = true;
                                showHighPriorityNotification("⚠️ Alerta VITA+: " + seniorName + " salió de la Zona Segura");
                            }
                        } else {
                            wasSafeZoneAlertShown = false;
                        }
                    }
                }

                if (batt != null && batt <= 15) {
                    if (!wasBatteryAlertShown) {
                        wasBatteryAlertShown = true;
                        showHighPriorityNotification("🔋 Batería baja: Al celular de " + seniorName + " le queda " + batt + "%");
                    }
                } else if (batt != null && batt > 20) {
                    wasBatteryAlertShown = false;
                }

                if (timestamp != null) {
                    long diffHours = (System.currentTimeMillis() - timestamp) / (1000 * 60 * 60);
                    int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                    boolean isDaytime = hour >= 8 && hour <= 22;

                    if (diffHours >= 3 && isDaytime) {
                        if (!wasInactivityAlertShown) {
                            wasInactivityAlertShown = true;
                            showHighPriorityNotification("📡 Sin señal: El teléfono de " + seniorName + " lleva más de 3 horas sin reportar ubicación");
                        }
                    } else {
                        wasInactivityAlertShown = false;
                    }
                }
            }
        });
    }

    private void showHighPriorityNotification(String message) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) {
            Intent intent = new Intent(this, CaregiverMainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification notif = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle("🚨 Alerta de Cuidado VITA+")
                    .setContentText(message)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                    .setSmallIcon(R.drawable.ic_marker_senior)
                    .setAutoCancel(true)
                    .setDefaults(Notification.DEFAULT_ALL)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pi)
                    .build();

            manager.notify((int) System.currentTimeMillis(), notif);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "VITA+ Cuidador Background Monitor",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Monitoreo en segundo plano de zona segura y batería");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        FirebaseManager.stopListening();
    }
}
