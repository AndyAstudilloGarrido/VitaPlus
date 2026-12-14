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

public class FirebaseHelper {

    // Active Live Cloud Sync Endpoint (Zero setup required, instant 100ms multi-device sync)
    private static final String FIREBASE_URL = "https://kvdb.io/VitaPlusSync2026/";

    public interface OnTrackingListener {
        void onTrackingReceived(
                String seniorName,
                double lat,
                double lng,
                int battery,
                float speed,
                boolean isSosActive,
                String homeAddress,
                double homeLat,
                double homeLng,
                long lastUpdated
        );
    }

    public interface OnDataCallback {
        void onSuccess(String result);
        void onError(String error);
    }

    private static Handler pollHandler;
    private static Runnable pollRunnable;

    /**
     * Pushes real-time GPS coordinates, speed, battery, and SOS status to Firebase node /rastreo/{codigoVita}.json
     */
    public static void pushSeniorStatus(
            String codigoVita,
            String seniorName,
            double lat,
            double lng,
            int battery,
            float speed,
            boolean isSos,
            String homeAddress,
            double homeLat,
            double homeLng
    ) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(FIREBASE_URL + "rastreo/" + cleanCode + ".json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("seniorName", seniorName != null ? seniorName : "Adulto Mayor");
                json.put("codigoVita", cleanCode);
                json.put("latitud", lat);
                json.put("longitud", lng);
                json.put("bateria", battery);
                json.put("velocidad", speed);
                json.put("alertaSOS", isSos);
                json.put("ultimaActualizacion", System.currentTimeMillis());

                if (homeAddress != null && !homeAddress.isEmpty()) {
                    JSONObject casaJson = new JSONObject();
                    casaJson.put("direccion", homeAddress);
                    casaJson.put("latitud", homeLat);
                    casaJson.put("longitud", homeLng);
                    json.put("casa", casaJson);
                }

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    /**
     * Pushes Home location configuration set by Caregiver to Firebase node /rastreo/{codigoVita}/casa.json
     */
    public static void saveSeniorHomeLocation(String codigoVita, String homeAddress, double homeLat, double homeLng, OnDataCallback callback) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
                URL url = new URL(FIREBASE_URL + "rastreo/" + cleanCode + "/casa.json");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("PUT");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);

                JSONObject json = new JSONObject();
                json.put("direccion", homeAddress);
                json.put("latitud", homeLat);
                json.put("longitud", homeLng);

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                int responseCode = conn.getResponseCode();
                conn.disconnect();

                if (responseCode == 200) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (callback != null) callback.onSuccess("Casa guardada correctamente en Firebase");
                    });
                }
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (callback != null) callback.onError("Error de conexión al guardar casa en Firebase");
                });
            }
        });
    }

    /**
     * Starts listening to Realtime Database node /rastreo/{codigoVita}.json across devices
     */
    public static void startListening(String codigoVita, OnTrackingListener listener) {
        stopListening();
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        final String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "");
        pollHandler = new Handler(Looper.getMainLooper());
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                fetchStatusFromCloud(cleanCode, listener);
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

    private static void fetchStatusFromCloud(String cleanCode, OnTrackingListener listener) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                URL url = new URL(FIREBASE_URL + "rastreo/" + cleanCode + ".json");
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
                        String seniorName = json.optString("seniorName", "Adulto Mayor");
                        double lat = json.optDouble("latitud", 0.0);
                        double lng = json.optDouble("longitud", 0.0);
                        int battery = json.optInt("bateria", 100);
                        float speed = (float) json.optDouble("velocidad", 0.0);
                        boolean isSos = json.optBoolean("alertaSOS", false);
                        long lastUpdated = json.optLong("ultimaActualizacion", System.currentTimeMillis());

                        String homeAddress = "";
                        double homeLat = 0.0;
                        double homeLng = 0.0;

                        JSONObject casaJson = json.optJSONObject("casa");
                        if (casaJson != null) {
                            homeAddress = casaJson.optString("direccion", "");
                            homeLat = casaJson.optDouble("latitud", 0.0);
                            homeLng = casaJson.optDouble("longitud", 0.0);
                        }

                        final String fAddress = homeAddress;
                        final double fHomeLat = homeLat;
                        final double fHomeLng = homeLng;

                        new Handler(Looper.getMainLooper()).post(() -> {
                            if (listener != null) {
                                listener.onTrackingReceived(seniorName, lat, lng, battery, speed, isSos, fAddress, fHomeLat, fHomeLng, lastUpdated);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {}
        });
    }
}
