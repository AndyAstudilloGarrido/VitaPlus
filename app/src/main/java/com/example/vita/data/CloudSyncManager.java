package com.example.vita.data;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class CloudSyncManager {

    private static final String SYNC_URL = "https://kvdb.io/VitaPlusSync2026/";

    public static class CloudSnapshot {
        public String seniorName = "Adulto Mayor";
        public String codigoVita = "";
        public double seniorLat = 0.0;
        public double seniorLng = 0.0;
        public int battery = 100;
        public float speed = 0.0f;
        public boolean isSosActive = false;

        public String homeAddress = "";
        public double homeLat = 0.0;
        public double homeLng = 0.0;
        public int safeRadiusMeters = 250;

        public double caregiverLat = 0.0;
        public double caregiverLng = 0.0;
        public long lastUpdated = System.currentTimeMillis();
    }

    public interface OnSyncListener {
        void onDataReceived(CloudSnapshot snapshot);
    }

    private static Handler pollHandler;
    private static Runnable pollRunnable;
    private static CloudSnapshot currentMemorySnapshot = new CloudSnapshot();

    public static CloudSnapshot getCurrentSnapshot() {
        return currentMemorySnapshot;
    }

    /**
     * Senior device updates GPS location, battery & SOS status to Cloud
     */
    public static void pushSeniorStatus(String codigoVita, String seniorName, double lat, double lng, int battery, float speed, boolean isSos) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        currentMemorySnapshot.codigoVita = codigoVita.trim().toUpperCase();
        if (seniorName != null && !seniorName.isEmpty()) currentMemorySnapshot.seniorName = seniorName;
        currentMemorySnapshot.seniorLat = lat;
        currentMemorySnapshot.seniorLng = lng;
        currentMemorySnapshot.battery = battery;
        currentMemorySnapshot.speed = speed;
        currentMemorySnapshot.isSosActive = isSos;
        currentMemorySnapshot.lastUpdated = System.currentTimeMillis();

        uploadFullSnapshot(currentMemorySnapshot);
    }

    /**
     * Caregiver device configures Home address and safe radius to Cloud
     */
    public static void pushHomeLocation(String codigoVita, String homeAddress, double homeLat, double homeLng, int radiusMeters) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        currentMemorySnapshot.codigoVita = codigoVita.trim().toUpperCase();
        currentMemorySnapshot.homeAddress = homeAddress != null ? homeAddress : "";
        currentMemorySnapshot.homeLat = homeLat;
        currentMemorySnapshot.homeLng = homeLng;
        currentMemorySnapshot.safeRadiusMeters = radiusMeters > 0 ? radiusMeters : 250;
        currentMemorySnapshot.lastUpdated = System.currentTimeMillis();

        uploadFullSnapshot(currentMemorySnapshot);
    }

    /**
     * Caregiver device updates Caregiver GPS location to Cloud
     */
    public static void pushCaregiverLocation(String codigoVita, double lat, double lng) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        currentMemorySnapshot.codigoVita = codigoVita.trim().toUpperCase();
        currentMemorySnapshot.caregiverLat = lat;
        currentMemorySnapshot.caregiverLng = lng;
        currentMemorySnapshot.lastUpdated = System.currentTimeMillis();

        uploadFullSnapshot(currentMemorySnapshot);
    }

    private static void uploadFullSnapshot(CloudSnapshot snapshot) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = snapshot.codigoVita.replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(SYNC_URL + cleanCode);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("seniorName", snapshot.seniorName);
                json.put("codigoVita", cleanCode);
                json.put("seniorLat", snapshot.seniorLat);
                json.put("seniorLng", snapshot.seniorLng);
                json.put("battery", snapshot.battery);
                json.put("speed", snapshot.speed);
                json.put("isSosActive", snapshot.isSosActive);

                json.put("homeAddress", snapshot.homeAddress);
                json.put("homeLat", snapshot.homeLat);
                json.put("homeLng", snapshot.homeLng);
                json.put("safeRadiusMeters", snapshot.safeRadiusMeters);

                json.put("caregiverLat", snapshot.caregiverLat);
                json.put("caregiverLng", snapshot.caregiverLng);
                json.put("lastUpdated", System.currentTimeMillis());

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    /**
     * Starts listening to Cloud Sync node for a given VITA Code across devices
     */
    public static void startSyncListening(String codigoVita, OnSyncListener listener) {
        stopSyncListening();
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        final String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
        pollHandler = new Handler(Looper.getMainLooper());
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                fetchCloudSnapshot(cleanCode, listener);
                if (pollHandler != null) {
                    pollHandler.postDelayed(this, 2000);
                }
            }
        };
        pollHandler.post(pollRunnable);
    }

    public static void stopSyncListening() {
        if (pollHandler != null && pollRunnable != null) {
            pollHandler.removeCallbacks(pollRunnable);
            pollHandler = null;
            pollRunnable = null;
        }
    }

    private static void fetchCloudSnapshot(String cleanCode, OnSyncListener listener) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                URL url = new URL(SYNC_URL + cleanCode);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                    StringBuilder builder = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        builder.append(line);
                    }
                    reader.close();
                    conn.disconnect();

                    String response = builder.toString();
                    if (!response.equals("null") && !response.isEmpty()) {
                        JSONObject json = new JSONObject(response);
                        CloudSnapshot snapshot = new CloudSnapshot();

                        snapshot.codigoVita = cleanCode;
                        snapshot.seniorName = json.optString("seniorName", "Adulto Mayor");
                        snapshot.seniorLat = json.optDouble("seniorLat", 0.0);
                        snapshot.seniorLng = json.optDouble("seniorLng", 0.0);
                        snapshot.battery = json.optInt("battery", 100);
                        snapshot.speed = (float) json.optDouble("speed", 0.0);
                        snapshot.isSosActive = json.optBoolean("isSosActive", false);

                        snapshot.homeAddress = json.optString("homeAddress", "");
                        snapshot.homeLat = json.optDouble("homeLat", 0.0);
                        snapshot.homeLng = json.optDouble("homeLng", 0.0);
                        snapshot.safeRadiusMeters = json.optInt("safeRadiusMeters", 250);

                        snapshot.caregiverLat = json.optDouble("caregiverLat", 0.0);
                        snapshot.caregiverLng = json.optDouble("caregiverLng", 0.0);
                        snapshot.lastUpdated = json.optLong("lastUpdated", System.currentTimeMillis());

                        currentMemorySnapshot = snapshot;

                        new Handler(Looper.getMainLooper()).post(() -> {
                            if (listener != null) {
                                listener.onDataReceived(snapshot);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {}
        });
    }
}
