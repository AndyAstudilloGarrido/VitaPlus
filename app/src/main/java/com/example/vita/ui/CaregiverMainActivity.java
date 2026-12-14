package com.example.vita.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Address;
import android.location.Geocoder;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.example.vita.R;
import com.example.vita.data.DatabaseHelper;
import com.example.vita.data.FirebaseManager;
import com.example.vita.data.SessionManager;
import com.example.vita.data.model.User;
import com.example.vita.utils.MapUtils;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.List;
import java.util.Locale;

public class CaregiverMainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 202;

    private TextView tvCaregiverName, tvMonitoredSeniorName, tvSafeZoneBadge, tvCaregiverBattery, tvCaregiverLastUpdated;
    private MaterialButton btnCenterSenior, btnCallSenior, btnSimulateGps, btnReminders;
    private MaterialCardView cardSosAlert;
    private ImageButton btnCaregiverLogout;
    private MapView caregiverMapView;

    private DatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private FusedLocationProviderClient fusedLocationClient;

    private User currentCaregiver;
    private User linkedSenior;

    private GeoPoint caregiverPoint = new GeoPoint(0.0, 0.0);
    private GeoPoint seniorPoint = new GeoPoint(0.0, 0.0);
    private GeoPoint homePoint = new GeoPoint(0.0, 0.0);

    private Marker seniorMarker;
    private Marker caregiverMarker;
    private Marker homeMarker;

    private Ringtone alarmRingtone;
    private Vibrator vibrator;
    private int safeRadiusMeters = 250;
    private boolean wasSosAlreadyTriggered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MapUtils.initOsmDroid(this);
        setContentView(R.layout.activity_caregiver_main);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootCaregiverLayout), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        dbHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        long userId = sessionManager.getUserId();
        currentCaregiver = dbHelper.getUserById(userId);
        if (currentCaregiver == null) {
            currentCaregiver = new User(2, "María Cuidadora", "maria@vita.com", "1234", User.ROLE_CAREGIVER, "VITA-101", "", 0, 0, "+56987654321");
        }

        linkedSenior = dbHelper.getSeniorByLinkedCode(currentCaregiver.getLinkedCode());
        if (linkedSenior == null) {
            linkedSenior = dbHelper.getUserById(1);
        }

        if (linkedSenior != null && linkedSenior.getHomeLat() != 0.0) {
            homePoint = new GeoPoint(linkedSenior.getHomeLat(), linkedSenior.getHomeLng());
        }

        initViews();

        caregiverMapView = findViewById(R.id.caregiverMapView);
        MapUtils.setupMapView(caregiverMapView);

        setupMapMarkers();
        setupListeners();
        checkPermissionsAndFetchCaregiverLocation();
        startCloudTracking();
    }

    private void initViews() {
        tvCaregiverName = findViewById(R.id.tvCaregiverName);
        tvMonitoredSeniorName = findViewById(R.id.tvMonitoredSeniorName);
        tvSafeZoneBadge = findViewById(R.id.tvSafeZoneBadge);
        tvCaregiverBattery = findViewById(R.id.tvCaregiverBattery);
        tvCaregiverLastUpdated = findViewById(R.id.tvCaregiverLastUpdated);
        btnCenterSenior = findViewById(R.id.btnCenterSenior);
        btnCallSenior = findViewById(R.id.btnCallSenior);
        btnSimulateGps = findViewById(R.id.btnSimulateGps);
        btnReminders = findViewById(R.id.btnReminders);
        cardSosAlert = findViewById(R.id.cardSosAlert);
        btnCaregiverLogout = findViewById(R.id.btnCaregiverLogout);

        cardSosAlert.setVisibility(View.GONE);
        tvCaregiverLastUpdated.setVisibility(View.GONE);
        tvCaregiverName.setText("Cuidador: " + currentCaregiver.getName());
        tvMonitoredSeniorName.setText(linkedSenior != null ? linkedSenior.getName() : "Adulto Mayor");
        btnSimulateGps.setText("Fijar Casa");
    }

    private void setupMapMarkers() {
        if (caregiverMapView == null) return;

        // 1. Senior Marker
        if (seniorPoint.getLatitude() != 0.0) {
            if (seniorMarker == null) {
                seniorMarker = MapUtils.addMarker(caregiverMapView, seniorPoint, linkedSenior != null ? linkedSenior.getName() : "Abuelo/a", "Ubicación en tiempo real", R.drawable.ic_marker_senior);
                caregiverMapView.getController().setCenter(seniorPoint);
            } else {
                seniorMarker.setPosition(seniorPoint);
                caregiverMapView.invalidate();
            }
        }

        // 2. Caregiver Marker
        if (caregiverPoint.getLatitude() != 0.0) {
            if (caregiverMarker == null) {
                caregiverMarker = MapUtils.addMarker(caregiverMapView, caregiverPoint, "Tú (Cuidador)", "Tu ubicación actual", R.drawable.ic_marker_caregiver);
            } else {
                caregiverMarker.setPosition(caregiverPoint);
                caregiverMapView.invalidate();
            }
        }

        // 3. Home Marker & Safe Zone
        if (homePoint.getLatitude() != 0.0) {
            if (homeMarker == null) {
                homeMarker = MapUtils.addMarker(caregiverMapView, homePoint, "Casa / Zona Segura", (linkedSenior != null && !linkedSenior.getHomeAddress().isEmpty()) ? linkedSenior.getHomeAddress() : "Casa", R.drawable.ic_marker_home);
                MapUtils.drawSafeZoneCircle(caregiverMapView, homePoint, safeRadiusMeters);
            } else {
                homeMarker.setPosition(homePoint);
                caregiverMapView.invalidate();
            }
        }
    }

    private void setupListeners() {
        btnCenterSenior.setOnClickListener(v -> {
            if (seniorPoint.getLatitude() != 0.0) {
                caregiverMapView.getController().animateTo(seniorPoint);
                caregiverMapView.getController().setZoom(17.5);
            } else if (caregiverPoint.getLatitude() != 0.0) {
                caregiverMapView.getController().animateTo(caregiverPoint);
                caregiverMapView.getController().setZoom(17.5);
            } else {
                Toast.makeText(this, "Esperando ubicación GPS...", Toast.LENGTH_SHORT).show();
            }
        });

        btnCallSenior.setOnClickListener(v -> {
            String phone = linkedSenior != null ? linkedSenior.getPhone() : "+56912345678";
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(Uri.parse("tel:" + phone));
            startActivity(intent);
        });

        btnSimulateGps.setOnClickListener(v -> showSetHomeAddressDialog());
        btnReminders.setOnClickListener(v -> showRemindersDialog());

        btnCaregiverLogout.setOnClickListener(v -> {
            FirebaseManager.stopListening();
            stopAlarmSound();
            sessionManager.logout();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        cardSosAlert.setOnClickListener(v -> {
            stopAlarmSound();
            wasSosAlreadyTriggered = false;
            FirebaseManager.clearEmergency(currentCaregiver.getLinkedCode());
            cardSosAlert.setVisibility(View.GONE);
            Toast.makeText(this, "Alarma SOS atendida y desactivada", Toast.LENGTH_SHORT).show();
        });
    }

    private int selectedHour = 8;
    private int selectedMinute = 0;

    private void showRemindersDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_reminders, null);
        TextInputEditText etMedName = dialogView.findViewById(R.id.etMedName);
        TextView tvSelectedTime = dialogView.findViewById(R.id.tvSelectedTime);
        MaterialButton btnPickTime = dialogView.findViewById(R.id.btnPickTime);
        MaterialButton btnAddReminder = dialogView.findViewById(R.id.btnAddReminder);

        btnPickTime.setOnClickListener(v -> {
            android.app.TimePickerDialog timePickerDialog = new android.app.TimePickerDialog(this, (view, hourOfDay, minute) -> {
                selectedHour = hourOfDay;
                selectedMinute = minute;
                tvSelectedTime.setText(String.format(Locale.getDefault(), "Hora programada: %02d:%02d", selectedHour, selectedMinute));
            }, selectedHour, selectedMinute, true);
            timePickerDialog.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("💊 Gestión de Pastillero")
                .setView(dialogView)
                .setNegativeButton("Cerrar", null)
                .create();

        btnAddReminder.setOnClickListener(v -> {
            String medName = etMedName.getText() != null ? etMedName.getText().toString().trim() : "";
            if (!medName.isEmpty()) {
                String code = currentCaregiver.getLinkedCode();
                if (code != null && !code.isEmpty()) {
                    String cleanCode = code.trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
                    com.google.firebase.database.DatabaseReference ref = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("rastreo").child(cleanCode).child("recordatorios").push();

                    java.util.Map<String, Object> map = new java.util.HashMap<>();
                    map.put("id", ref.getKey());
                    map.put("title", medName);
                    map.put("hour", selectedHour);
                    map.put("minute", selectedMinute);
                    map.put("active", true);
                    ref.setValue(map);

                    Toast.makeText(this, "Recordatorio guardado con éxito", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                }
            } else {
                Toast.makeText(this, "Ingresa el nombre del medicamento", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    private void showSetHomeAddressDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_set_home, null);
        TextInputEditText etHomeInput = dialogView.findViewById(R.id.etHomeInput);

        new AlertDialog.Builder(this)
                .setTitle("🏡 Fijar Ubicación de Casa y Zona Segura")
                .setMessage("Establece la ubicación del hogar y el perímetro de seguridad (250m) para recibir alertas automáticas.")
                .setView(dialogView)
                .setPositiveButton("Usar mi ubicación actual", (dialog, which) -> {
                    if (caregiverPoint.getLatitude() != 0.0) {
                        saveHomeLocation("Casa de " + (linkedSenior != null ? linkedSenior.getName() : "Abuelo"), caregiverPoint.getLatitude(), caregiverPoint.getLongitude());
                    } else {
                        Toast.makeText(this, "Obteniendo GPS actual...", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Buscar Dirección", (dialog, which) -> {
                    String input = etHomeInput.getText() != null ? etHomeInput.getText().toString().trim() : "";
                    if (!input.isEmpty()) {
                        geocodeAndSaveHome(input);
                    } else {
                        Toast.makeText(this, "Ingresa una dirección válida", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void geocodeAndSaveHome(String addressString) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            
            // Try multiple variations for Chilean cities (Iquique, Santiago, etc.)
            String[] queries = new String[] {
                addressString,
                addressString + ", Iquique, Chile",
                addressString + ", Chile"
            };

            for (String q : queries) {
                try {
                    List<Address> addresses = geocoder.getFromLocationName(q, 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        Address addr = addresses.get(0);
                        if (addr.hasLatitude() && addr.hasLongitude()) {
                            saveHomeLocation(addressString, addr.getLatitude(), addr.getLongitude());
                            return;
                        }
                    }
                } catch (Exception ignored) {}
            }

            new AlertDialog.Builder(this)
                    .setTitle("📍 Dirección no encontrada")
                    .setMessage("No pudimos encontrar '" + addressString + "'.\n\nSugerencia: Puedes incluir la ciudad (ej: 'Baquedano 123, Iquique'), o pararte en la puerta de la casa y presionar 'Usar mi ubicación actual' para registrarla con precisión GPS exacta.")
                    .setPositiveButton("Usar Ubicación Actual", (d, w) -> {
                        if (caregiverPoint.getLatitude() != 0.0) {
                            saveHomeLocation("Casa de " + (linkedSenior != null ? linkedSenior.getName() : "Abuelo"), caregiverPoint.getLatitude(), caregiverPoint.getLongitude());
                        } else {
                            Toast.makeText(this, "Obteniendo GPS actual...", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Intentar de nuevo", (d, w) -> showSetHomeAddressDialog())
                    .show();

        } catch (Exception e) {
            Toast.makeText(this, "Error al buscar la dirección.", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveHomeLocation(String address, double lat, double lng) {
        homePoint = new GeoPoint(lat, lng);
        if (linkedSenior != null) {
            linkedSenior.setHomeAddress(address);
            linkedSenior.setHomeLat(lat);
            linkedSenior.setHomeLng(lng);
            dbHelper.updateUserHome(linkedSenior.getId(), address, lat, lng);
        }

        String code = currentCaregiver.getLinkedCode();
        FirebaseManager.pushHomeLocation(code, address, lat, lng, 250);
        Toast.makeText(this, "¡Ubicación de Casa fijada en OpenStreetMap!", Toast.LENGTH_SHORT).show();
        setupMapMarkers();
    }

    private void checkPermissionsAndFetchCaregiverLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_CODE);
        } else {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            caregiverPoint = new GeoPoint(location.getLatitude(), location.getLongitude());
                            FirebaseManager.pushCaregiverTelemetry(currentCaregiver.getLinkedCode(), location.getLatitude(), location.getLongitude());
                            setupMapMarkers();
                        }
                    });
        }
    }

    private void startCloudTracking() {
        FirebaseManager.listenToTracking(currentCaregiver.getLinkedCode(), snapshot -> {
            com.google.firebase.database.DataSnapshot seniorSnap = snapshot.child("senior");
            if (seniorSnap.exists()) {
                String seniorName = seniorSnap.child("name").getValue(String.class);
                Double lat = seniorSnap.child("lat").getValue(Double.class);
                Double lng = seniorSnap.child("lng").getValue(Double.class);
                Long batt = seniorSnap.child("battery").getValue(Long.class);

                if (seniorName != null) tvMonitoredSeniorName.setText(seniorName);
                if (lat != null && lng != null && lat != 0.0 && lng != 0.0) {
                    seniorPoint = new GeoPoint(lat, lng);
                    setupMapMarkers();
                }
                if (batt != null) {
                    tvCaregiverBattery.setText("🔋 Batería: " + batt + "%");
                    if (batt < 20) {
                        tvCaregiverBattery.setTextColor(Color.RED);
                    } else {
                        tvCaregiverBattery.setTextColor(Color.parseColor("#4B5563"));
                    }
                }
            }

            com.google.firebase.database.DataSnapshot casaSnap = snapshot.child("casa");
            if (casaSnap.exists()) {
                String dir = casaSnap.child("direccion").getValue(String.class);
                Double cLat = casaSnap.child("lat").getValue(Double.class);
                Double cLng = casaSnap.child("lng").getValue(Double.class);
                Long rad = casaSnap.child("radioSeguroMetros").getValue(Long.class);

                if (cLat != null && cLng != null && cLat != 0.0 && cLng != 0.0) {
                    GeoPoint newHome = new GeoPoint(cLat, cLng);
                    if (!newHome.equals(homePoint)) {
                        homePoint = newHome;
                        if (rad != null) safeRadiusMeters = rad.intValue();
                        if (linkedSenior != null) {
                            linkedSenior.setHomeAddress(dir != null ? dir : "Casa");
                            linkedSenior.setHomeLat(cLat);
                            linkedSenior.setHomeLng(cLng);
                        }
                        setupMapMarkers();
                    }
                }
            }

            com.google.firebase.database.DataSnapshot emSnap = snapshot.child("emergencia");
            boolean isSosActive = false;
            if (emSnap.exists()) {
                Boolean act = emSnap.child("activa").getValue(Boolean.class);
                if (act != null) isSosActive = act;
            }

            double distFromHome = (homePoint.getLatitude() != 0.0 && seniorPoint.getLatitude() != 0.0)
                    ? MapUtils.calculateDistanceMeters(seniorPoint, homePoint) : 0.0;

            if (isSosActive) {
                if (!wasSosAlreadyTriggered) {
                    wasSosAlreadyTriggered = true;
                    cardSosAlert.setVisibility(View.VISIBLE);
                    tvSafeZoneBadge.setText("🚨 ALERTA SOS ACTIVADA");
                    tvSafeZoneBadge.setTextColor(Color.WHITE);
                    tvSafeZoneBadge.setBackgroundColor(Color.RED);
                    playAlarmSound();
                }
            } else {
                if (cardSosAlert.getVisibility() != View.VISIBLE) {
                    wasSosAlreadyTriggered = false;
                }

                if (distFromHome > safeRadiusMeters && homePoint.getLatitude() != 0.0) {
                    cardSosAlert.setVisibility(View.GONE);
                    tvSafeZoneBadge.setText("⚠️ FUERA DE ZONA SEGURA (" + (int) distFromHome + "m)");
                    tvSafeZoneBadge.setTextColor(Color.WHITE);
                    tvSafeZoneBadge.setBackgroundColor(Color.parseColor("#E65100"));
                    stopAlarmSound();
                } else {
                    cardSosAlert.setVisibility(View.GONE);
                    tvSafeZoneBadge.setText("DENTRO DE ZONA SEGURA");
                    tvSafeZoneBadge.setTextColor(Color.parseColor("#2E7D32"));
                    tvSafeZoneBadge.setBackgroundColor(Color.parseColor("#E8F5E9"));
                    stopAlarmSound();
                }
            }
        });
    }

    private void playAlarmSound() {
        try {
            if (alarmRingtone == null) {
                Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (alarmUri == null) {
                    alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                }
                alarmRingtone = RingtoneManager.getRingtone(this, alarmUri);
            }
            if (alarmRingtone != null && !alarmRingtone.isPlaying()) {
                alarmRingtone.play();
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(new long[]{0, 500, 500, 500}, 0);
            }
        } catch (Exception ignored) {}
    }

    private void stopAlarmSound() {
        try {
            if (alarmRingtone != null && alarmRingtone.isPlaying()) {
                alarmRingtone.stop();
            }
            if (vibrator != null) {
                vibrator.cancel();
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            checkPermissionsAndFetchCaregiverLocation();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAlarmSound();
        FirebaseManager.stopListening();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (caregiverMapView != null) caregiverMapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (caregiverMapView != null) caregiverMapView.onPause();
    }
}
