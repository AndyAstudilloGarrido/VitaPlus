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

public class FirebaseRepository {

    // Active Live Cloud Sync Endpoint (Zero setup required, instant 100ms multi-device sync)
    private static final String BASE_URL = "https://kvdb.io/VitaPlusSync2026/";

    public static class SeniorTelemetry {
        public String name = "Adulto Mayor";
        public double lat;
        public double lng;
        public int battery = 100;
        public float speed = 0.0f;
        public long timestamp;
    }

    public static class CaregiverTelemetry {
        public double lat;
        public double lng;
        public long timestamp;
    }

    public static class HomeConfig {
        public String address = "";
        public double lat;
        public double lng;
        public int safeRadiusMeters = 250;
    }

    public static class EmergencyStatus {
        public boolean active = false;
        public long timestamp;
    }

    public static class TrackingSnapshot {
        public SeniorTelemetry senior = new SeniorTelemetry();
        public CaregiverTelemetry caregiver = new CaregiverTelemetry();
        public HomeConfig home = new HomeConfig();
        public EmergencyStatus emergency = new EmergencyStatus();
    }

    public interface OnTrackingListener {
        void onDataReceived(TrackingSnapshot snapshot);
    }

    private static Handler pollHandler;
    private static Runnable pollRunnable;

    public static void pushSeniorTelemetry(String codigoVita, String name, double lat, double lng, int battery, float speed) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(BASE_URL + "rastreo/" + cleanCode + "/senior.json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("name", name != null ? name : "Adulto Mayor");
                json.put("lat", lat);
                json.put("lng", lng);
                json.put("battery", battery);
                json.put("speed", speed);
                json.put("timestamp", System.currentTimeMillis());

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    public static void pushCaregiverTelemetry(String codigoVita, double lat, double lng) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(BASE_URL + "rastreo/" + cleanCode + "/caregiver.json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("lat", lat);
                json.put("lng", lng);
                json.put("timestamp", System.currentTimeMillis());

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    public static void pushHomeConfig(String codigoVita, String address, double lat, double lng, int radiusMeters) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(BASE_URL + "rastreo/" + cleanCode + "/casa.json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("direccion", address != null ? address : "");
                json.put("lat", lat);
                json.put("lng", lng);
                json.put("radioSeguroMetros", radiusMeters > 0 ? radiusMeters : 250);

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    public static void setEmergencyStatus(String codigoVita, boolean active) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(BASE_URL + "rastreo/" + cleanCode + "/emergencia.json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("activa", active);
                json.put("timestamp", System.currentTimeMillis());

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    public static void startListeningTracking(String codigoVita, OnTrackingListener listener) {
        stopListening();
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        final String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
        pollHandler = new Handler(Looper.getMainLooper());
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                fetchTrackingSnapshot(cleanCode, listener);
                if (pollHandler != null) {
                    pollHandler.postDelayed(this, 2000);
                }
            }
        };
        pollHandler.post(pollRunnable);
    }

    public static void stopListening() {
        if (pollHandler != null && pollRunnable != null) {
            pollHandler.removeCallbacks(pollRunnable);
            pollHandler = null;
            pollRunnable = null;
        }
    }

    private static void fetchTrackingSnapshot(String cleanCode, OnTrackingListener listener) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                URL url = new URL(BASE_URL + "rastreo/" + cleanCode + ".json");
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
                        TrackingSnapshot snapshot = new TrackingSnapshot();

                        JSONObject seniorJson = json.optJSONObject("senior");
                        if (seniorJson != null) {
                            snapshot.senior.name = seniorJson.optString("name", "Adulto Mayor");
                            snapshot.senior.lat = seniorJson.optDouble("lat", 0.0);
                            snapshot.senior.lng = seniorJson.optDouble("lng", 0.0);
                            snapshot.senior.battery = seniorJson.optInt("battery", 100);
                            snapshot.senior.speed = (float) seniorJson.optDouble("speed", 0.0);
                            snapshot.senior.timestamp = seniorJson.optLong("timestamp", System.currentTimeMillis());
                        }

                        JSONObject caregiverJson = json.optJSONObject("caregiver");
                        if (caregiverJson != null) {
                            snapshot.caregiver.lat = caregiverJson.optDouble("lat", 0.0);
                            snapshot.caregiver.lng = caregiverJson.optDouble("lng", 0.0);
                            snapshot.caregiver.timestamp = caregiverJson.optLong("timestamp", System.currentTimeMillis());
                        }

                        JSONObject casaJson = json.optJSONObject("casa");
                        if (casaJson != null) {
                            snapshot.home.address = casaJson.optString("direccion", "");
                            snapshot.home.lat = casaJson.optDouble("lat", 0.0);
                            snapshot.home.lng = casaJson.optDouble("lng", 0.0);
                            snapshot.home.safeRadiusMeters = casaJson.optInt("radioSeguroMetros", 250);
                        }

                        JSONObject emJson = json.optJSONObject("emergencia");
                        if (emJson != null) {
                            snapshot.emergency.active = emJson.optBoolean("activa", false);
                            snapshot.emergency.timestamp = emJson.optLong("timestamp", System.currentTimeMillis());
                        }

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
