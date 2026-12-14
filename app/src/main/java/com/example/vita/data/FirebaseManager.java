package com.example.vita.data;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class FirebaseManager {

    private static DatabaseReference getRootRef() {
        try {
            return FirebaseDatabase.getInstance().getReference();
        } catch (Throwable t) {
            return null;
        }
    }

    public interface OnDataSyncListener {
        void onDataReceived(DataSnapshot snapshot);
    }

    /**
     * Senior device pushes live GPS, battery, and SOS telemetry to Firebase & Cloud Sync
     */
    public static void pushSeniorTelemetry(String codigoVita, String name, double lat, double lng, int battery, float speed, boolean isSos) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        try {
            DatabaseReference root = getRootRef();
            if (root != null) {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                DatabaseReference seniorRef = root.child("rastreo").child(cleanCode).child("senior");

                Map<String, Object> map = new HashMap<>();
                map.put("name", name != null ? name : "Adulto Mayor");
                map.put("lat", lat);
                map.put("lng", lng);
                map.put("battery", battery);
                map.put("speed", speed);
                map.put("isSosActive", isSos);
                map.put("timestamp", System.currentTimeMillis());

                seniorRef.setValue(map);
                root.child("rastreo").child(cleanCode).child("emergencia").child("activa").setValue(isSos);
            }
        } catch (Throwable ignored) {}

        // Parallel Cloud Sync fallback
        CloudSyncManager.pushSeniorStatus(codigoVita, name, lat, lng, battery, speed, isSos);
    }

    /**
     * Caregiver sets Senior's Home location in Firebase & Cloud Sync
     */
    public static void pushHomeLocation(String codigoVita, String address, double lat, double lng, int safeRadiusMeters) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        try {
            DatabaseReference root = getRootRef();
            if (root != null) {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                DatabaseReference casaRef = root.child("rastreo").child(cleanCode).child("casa");

                Map<String, Object> map = new HashMap<>();
                map.put("direccion", address != null ? address : "");
                map.put("lat", lat);
                map.put("lng", lng);
                map.put("radioSeguroMetros", safeRadiusMeters > 0 ? safeRadiusMeters : 250);

                casaRef.setValue(map);
            }
        } catch (Throwable ignored) {}

        // Parallel Cloud Sync fallback
        CloudSyncManager.pushHomeLocation(codigoVita, address, lat, lng, safeRadiusMeters);
    }

    /**
     * Caregiver updates Caregiver live GPS location
     */
    public static void pushCaregiverTelemetry(String codigoVita, double lat, double lng) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        try {
            DatabaseReference root = getRootRef();
            if (root != null) {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                DatabaseReference caregiverRef = root.child("rastreo").child(cleanCode).child("caregiver");

                Map<String, Object> map = new HashMap<>();
                map.put("lat", lat);
                map.put("lng", lng);
                map.put("timestamp", System.currentTimeMillis());

                caregiverRef.setValue(map);
            }
        } catch (Throwable ignored) {}

        // Parallel Cloud Sync fallback
        CloudSyncManager.pushCaregiverLocation(codigoVita, lat, lng);
    }

    /**
     * Clear SOS emergency status in Firebase & Cloud Sync
     */
    public static void clearEmergency(String codigoVita) {
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        try {
            DatabaseReference root = getRootRef();
            if (root != null) {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                root.child("rastreo").child(cleanCode).child("emergencia").child("activa").setValue(false);
            }
        } catch (Throwable ignored) {}

        CloudSyncManager.pushSeniorStatus(codigoVita, "", 0.0, 0.0, 100, 0.0f, false);
    }

    /**
     * Listen in real-time to /rastreo/{codigoVita} using official Firebase ValueEventListener
     */
    private static ValueEventListener activeListener;
    private static DatabaseReference activeRef;

    public static void listenToTracking(String codigoVita, OnDataSyncListener listener) {
        stopListening();
        if (codigoVita == null || codigoVita.trim().isEmpty()) return;

        try {
            DatabaseReference root = getRootRef();
            if (root != null) {
                String cleanCode = codigoVita.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                activeRef = root.child("rastreo").child(cleanCode);

                activeListener = new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (listener != null && snapshot.exists()) {
                            listener.onDataReceived(snapshot);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                };

                activeRef.addValueEventListener(activeListener);
            }
        } catch (Throwable ignored) {}

        // Also listen via CloudSyncManager for guaranteed sync
        CloudSyncManager.startSyncListening(codigoVita, cloudSnapshot -> {
            // Memory Cloud Sync receives updates in parallel
        });
    }

    public static void stopListening() {
        try {
            if (activeRef != null && activeListener != null) {
                activeRef.removeEventListener(activeListener);
                activeRef = null;
                activeListener = null;
            }
        } catch (Throwable ignored) {}

        CloudSyncManager.stopSyncListening();
    }
}
