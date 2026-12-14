package com.example.vita.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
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
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class SeniorMainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_LOCATION = 101;

    private TextView tvSeniorGreeting, tvSeniorInfo, tvGuidanceText;
    private MaterialButton btnSos, btnWhereAmI, btnGoHome, btnCallCaregiver, btnVoiceCommand;
    private MaterialCardView cardGuidance;
    private ImageButton btnSeniorLogout;
    private MapView seniorMapView;

    private DatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private TextToSpeech tts;

    private User currentSenior;
    private GeoPoint currentSeniorPoint = new GeoPoint(0.0, 0.0);
    private GeoPoint caregiverPoint = new GeoPoint(0.0, 0.0);
    private GeoPoint homePoint = new GeoPoint(0.0, 0.0);
    private Marker seniorMarker;
    private Marker caregiverMarker;
    private Marker homeMarker;
    private org.osmdroid.views.overlay.Polyline currentRoutePolyline;
    private boolean isFirstLocationReceived = false;
    private com.example.vita.utils.FallDetectorManager fallDetectorManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MapUtils.initOsmDroid(this);
        setContentView(R.layout.activity_senior_main);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.getDefault());
            }
        });

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootSeniorLayout), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        dbHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        long userId = sessionManager.getUserId();
        currentSenior = dbHelper.getUserById(userId);
        if (currentSenior == null) {
            currentSenior = new User(1, "Abuelo Juan", "abuelo@vita.com", "1234", User.ROLE_SENIOR, "VITA-101", "", 0, 0, "+56912345678");
        }

        if (currentSenior.getHomeLat() != 0.0) {
            homePoint = new GeoPoint(currentSenior.getHomeLat(), currentSenior.getHomeLng());
        }

        seniorMapView = findViewById(R.id.seniorMapView);
        MapUtils.setupMapView(seniorMapView);

        initViews();
        setupMapMarkers();
        setupListeners();
        setupLocationUpdates();
        checkLocationPermission();
        startListeningForUpdatesFromCloud();
        startReminderChecker();

        fallDetectorManager = new com.example.vita.utils.FallDetectorManager(this, currentSenior.getLinkedCode(), () -> {});
        fallDetectorManager.startListening();

        tvSeniorGreeting.setOnLongClickListener(v -> {
            if (fallDetectorManager != null) {
                fallDetectorManager.triggerDemo();
            }
            return true;
        });
    }

    private void initViews() {
        tvSeniorGreeting = findViewById(R.id.tvSeniorGreeting);
        tvSeniorInfo = findViewById(R.id.tvSeniorInfo);
        tvGuidanceText = findViewById(R.id.tvGuidanceText);
        btnSos = findViewById(R.id.btnSos);
        btnWhereAmI = findViewById(R.id.btnWhereAmI);
        btnGoHome = findViewById(R.id.btnGoHome);
        btnCallCaregiver = findViewById(R.id.btnCallCaregiver);
        btnVoiceCommand = findViewById(R.id.btnVoiceCommand);
        cardGuidance = findViewById(R.id.cardGuidance);
        btnSeniorLogout = findViewById(R.id.btnSeniorLogout);

        tvSeniorGreeting.setText("¡Hola, " + currentSenior.getName() + "!");
        tvSeniorInfo.setText("Código: " + currentSenior.getLinkedCode() + " | Batería: " + getRealBatteryLevel() + "%");
    }

    private void setupMapMarkers() {
        if (seniorMapView == null) return;

        // 1. Senior Marker
        if (currentSeniorPoint.getLatitude() != 0.0) {
            if (seniorMarker == null) {
                seniorMarker = MapUtils.addMarker(seniorMapView, currentSeniorPoint, "Tú (Adulto Mayor)", "Ubicación actual", R.drawable.ic_marker_senior);
                seniorMapView.getController().setCenter(currentSeniorPoint);
            } else {
                seniorMarker.setPosition(currentSeniorPoint);
                seniorMapView.invalidate();
            }
        }

        // 2. Caregiver Marker
        if (caregiverPoint.getLatitude() != 0.0) {
            if (caregiverMarker == null) {
                caregiverMarker = MapUtils.addMarker(seniorMapView, caregiverPoint, "Tu Cuidador", "Ubicación del cuidador", R.drawable.ic_marker_caregiver);
            } else {
                caregiverMarker.setPosition(caregiverPoint);
                seniorMapView.invalidate();
            }
        }

        // 3. Home Marker
        if (homePoint.getLatitude() != 0.0) {
            if (homeMarker == null) {
                homeMarker = MapUtils.addMarker(seniorMapView, homePoint, "Mi Casa", currentSenior.getHomeAddress(), R.drawable.ic_marker_home);
            } else {
                homeMarker.setPosition(homePoint);
                seniorMapView.invalidate();
            }
        }
    }

    private void setupListeners() {
        btnWhereAmI.setOnClickListener(v -> fetchFreshLocationAndCenter());
        btnGoHome.setOnClickListener(v -> handleGoHomeAction());
        btnSos.setOnClickListener(v -> triggerSosEmergency());
        btnCallCaregiver.setOnClickListener(v -> callCaregiver());
        btnVoiceCommand.setOnClickListener(v -> startVoiceRecognition());
        cardGuidance.setOnClickListener(v -> showCancelGuidanceDialog());
        btnSeniorLogout.setOnClickListener(v -> {
            FirebaseManager.stopListening();
            sessionManager.logout();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void startVoiceRecognition() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 303);
            return;
        }

        try {
            android.content.Intent intent = new android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "es-ES");
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Di un comando: 'Ir a casa', 'Ayuda' o 'Llamar'");

            android.speech.SpeechRecognizer recognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new android.speech.RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { speakText("Te escucho..."); }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onError(int error) { speakText("No pude escuchar bien, intenta de nuevo"); }
                @Override
                public void onResults(Bundle results) {
                    java.util.ArrayList<String> matches = results.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        String spoken = matches.get(0).toLowerCase(Locale.ROOT);
                        if (spoken.contains("casa") || spoken.contains("volver") || spoken.contains("perdí")) {
                            handleGoHomeAction();
                        } else if (spoken.contains("ayuda") || spoken.contains("socorro") || spoken.contains("emergencia") || spoken.contains("caí")) {
                            triggerSosEmergency();
                        } else if (spoken.contains("llamar") || spoken.contains("cuidador")) {
                            callCaregiver();
                        } else {
                            speakText("No entendí. Puedes decir: Ir a casa, Ayuda o Llamar");
                        }
                    }
                }
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });
            recognizer.startListening(intent);
        } catch (Exception e) {
            Toast.makeText(this, "El reconocimiento de voz no está disponible en este dispositivo", Toast.LENGTH_SHORT).show();
        }
    }

    private void startListeningForUpdatesFromCloud() {
        FirebaseManager.listenToTracking(currentSenior.getLinkedCode(), snapshot -> {
            com.google.firebase.database.DataSnapshot casaSnap = snapshot.child("casa");
            if (casaSnap.exists()) {
                String dir = casaSnap.child("direccion").getValue(String.class);
                Double cLat = casaSnap.child("lat").getValue(Double.class);
                Double cLng = casaSnap.child("lng").getValue(Double.class);

                if (cLat != null && cLng != null && cLat != 0.0 && cLng != 0.0) {
                    homePoint = new GeoPoint(cLat, cLng);
                    currentSenior.setHomeLat(cLat);
                    currentSenior.setHomeLng(cLng);
                    if (dir != null) {
                        currentSenior.setHomeAddress(dir);
                    }
                    dbHelper.updateUserHome(currentSenior.getId(), currentSenior.getHomeAddress(), cLat, cLng);
                }
            }

            com.google.firebase.database.DataSnapshot cgSnap = snapshot.child("caregiver");
            if (cgSnap.exists()) {
                Double cgLat = cgSnap.child("lat").getValue(Double.class);
                Double cgLng = cgSnap.child("lng").getValue(Double.class);
                if (cgLat != null && cgLng != null && cgLat != 0.0 && cgLng != 0.0) {
                    caregiverPoint = new GeoPoint(cgLat, cgLng);
                }
            }

            com.google.firebase.database.DataSnapshot emSnap = snapshot.child("emergencia");
            if (emSnap.exists()) {
                Boolean act = emSnap.child("activa").getValue(Boolean.class);
                if (act != null && !act) {
                    isSosActiveState = false;
                    dbHelper.updateSeniorStatus(currentSenior.getId(), currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude(), getRealBatteryLevel(), false);
                }
            }

            setupMapMarkers();
        });
    }

    private void handleGoHomeAction() {
        if (homePoint.getLatitude() == 0.0 || currentSenior.getHomeLat() == 0.0) {
            speakText("Tu cuidador aún no ha guardado la dirección de casa");
            new AlertDialog.Builder(this)
                    .setTitle("🏡 Casa No Configurada")
                    .setMessage("Tu cuidador o familiar aún no ha configurado la ubicación de tu casa en la app. Puedes configurarla ahora o solicitar a tu cuidador que la fije desde su panel.")
                    .setPositiveButton("Configurar Ahora", (dialog, which) -> showSetHomeAddressDialog())
                    .setNegativeButton("Cerrar", null)
                    .show();
        } else {
            speakText("Iniciando guiado hacia tu casa");
            startRouteToHome();
            launchGoogleMapsTurnByTurn();
        }
    }

    private void speakText(String text) {
        if (tts != null) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "VitaSpeech");
        }
    }

    private void launchGoogleMapsTurnByTurn() {
        if (homePoint.getLatitude() != 0.0) {
            try {
                String uri = String.format(Locale.US, "google.navigation:q=%.6f,%.6f&mode=w", homePoint.getLatitude(), homePoint.getLongitude());
                Intent navIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                navIntent.setPackage("com.google.android.apps.maps");
                if (navIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(navIntent);
                }
            } catch (Exception ignored) {}
        }
    }

    private void showSetHomeAddressDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_set_home, null);
        TextInputEditText etHomeInput = dialogView.findViewById(R.id.etHomeInput);

        new AlertDialog.Builder(this)
                .setTitle("🏡 Configurar la Dirección de tu Casa")
                .setMessage("Aún no tienes guardada la dirección de tu casa. Ingresa la calle o presiona 'Usar mi ubicación actual'.")
                .setView(dialogView)
                .setPositiveButton("Usar mi ubicación actual", (dialog, which) -> {
                    String streetStr = getStreetAddress(currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude());
                    saveHomeAddress(streetStr, currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude());
                })
                .setNeutralButton("Buscar Dirección", (dialog, which) -> {
                    String input = etHomeInput.getText() != null ? etHomeInput.getText().toString().trim() : "";
                    if (!input.isEmpty()) {
                        geocodeAndSaveHome(input);
                    } else {
                        Toast.makeText(this, "Ingresa una dirección o usa tu ubicación actual", Toast.LENGTH_SHORT).show();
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
                            saveHomeAddress(addressString, addr.getLatitude(), addr.getLongitude());
                            return;
                        }
                    }
                } catch (Exception ignored) {}
            }

            new AlertDialog.Builder(this)
                    .setTitle("📍 Dirección no encontrada")
                    .setMessage("No pudimos encontrar '" + addressString + "'.\n\nSugerencia: Puedes incluir la ciudad (ej: 'Baquedano 123, Iquique'), o pararte en la puerta de tu casa y presionar 'Usar mi ubicación actual' para guardarla con precisión GPS exacta.")
                    .setPositiveButton("Usar Ubicación Actual", (d, w) -> {
                        String streetStr = getStreetAddress(currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude());
                        saveHomeAddress(streetStr, currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude());
                    })
                    .setNegativeButton("Intentar de nuevo", (d, w) -> showSetHomeAddressDialog())
                    .show();

        } catch (Exception e) {
            Toast.makeText(this, "Error al buscar la dirección. Usa tu ubicación actual.", Toast.LENGTH_LONG).show();
        }
    }

    private void saveHomeAddress(String address, double lat, double lng) {
        homePoint = new GeoPoint(lat, lng);
        currentSenior.setHomeAddress(address);
        currentSenior.setHomeLat(lat);
        currentSenior.setHomeLng(lng);

        dbHelper.updateUserHome(currentSenior.getId(), address, lat, lng);

        FirebaseManager.pushHomeLocation(
                currentSenior.getLinkedCode(),
                address, lat, lng, 250
        );

        showLocationInfoDialog("🏡 Dirección de Casa Guardada", "Se ha guardado la ubicación de tu casa en:\n\n" + address);
        setupMapMarkers();
        startRouteToHome();
    }

    private void startRouteToHome() {
        setupMapMarkers();

        MapUtils.drawStreetRouteToHome(seniorMapView, currentSeniorPoint, homePoint, result -> {
            if (currentSeniorPoint.getLatitude() != 0.0) {
                seniorMapView.getController().animateTo(currentSeniorPoint);
                seniorMapView.getController().setZoom(17.5);
            }

            if (currentRoutePolyline != null) {
                seniorMapView.getOverlays().remove(currentRoutePolyline);
            }
            currentRoutePolyline = result.polyline;

            cardGuidance.setVisibility(View.VISIBLE);
            tvGuidanceText.setText("🏡 Guiando a casa (" + (int) result.distanceMeters + "m)\nToca aquí para cancelar");

            showRouteStepsDialog(result.stepInstructions, (int) result.distanceMeters);
        });
    }

    private void showCancelGuidanceDialog() {
        new AlertDialog.Builder(this)
                .setTitle("🧭 ¿Cancelar Guía hacia Casa?")
                .setMessage("¿Deseas finalizar y limpiar la ruta de navegación del mapa?")
                .setPositiveButton("Sí, cancelar guía", (dialog, which) -> {
                    cardGuidance.setVisibility(View.GONE);
                    if (currentRoutePolyline != null) {
                        seniorMapView.getOverlays().remove(currentRoutePolyline);
                        currentRoutePolyline = null;
                        seniorMapView.invalidate();
                    }
                    speakText("Guía cancelada");
                    Toast.makeText(this, "Guía hacia casa cancelada", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Continuar guiado", null)
                .show();
    }

    private void showRouteStepsDialog(List<String> steps, int totalMeters) {
        StringBuilder message = new StringBuilder();
        message.append("Distancia total a caminar: ").append(totalMeters).append(" metros.\n\n");
        message.append("Indicaciones paso a paso:\n\n");

        if (steps != null && !steps.isEmpty()) {
            for (int i = 0; i < steps.size(); i++) {
                message.append(i + 1).append(") ").append(steps.get(i)).append("\n\n");
            }
        } else {
            message.append("Sigue la línea azul marcada en el mapa por las calles.");
        }

        new AlertDialog.Builder(this)
                .setTitle("🧭 Pasos para Llegar a Casa")
                .setMessage(message.toString().trim())
                .setPositiveButton("VER EN EL MAPA", null)
                .show();
    }

    private void setupLocationUpdates() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                if (locationResult.getLastLocation() != null) {
                    updateLocationOnMap(locationResult.getLastLocation().getLatitude(), locationResult.getLastLocation().getLongitude());
                }
            }
        };
    }

    private void fetchFreshLocationAndCenter() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            updateLocationOnMap(location.getLatitude(), location.getLongitude());
                            seniorMapView.getController().animateTo(currentSeniorPoint);
                            seniorMapView.getController().setZoom(18.0);

                            String addressText = getStreetAddress(location.getLatitude(), location.getLongitude());
                            showLocationInfoDialog("📍 Tu Ubicación Actual", "Te encuentras en:\n\n" + addressText);
                        } else {
                            showLocationInfoDialog("📍 Tu Ubicación Actual", "Te encuentras en:\n\n" + (currentSenior.getHomeAddress().isEmpty() ? "Ubicación detectada por GPS" : currentSenior.getHomeAddress()));
                        }
                    });
        } else {
            checkLocationPermission();
        }
    }

    private void showLocationInfoDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("ENTENDIDO", null)
                .setCancelable(false)
                .show();
    }

    private int getRealBatteryLevel() {
        try {
            android.os.BatteryManager batteryManager = (android.os.BatteryManager) getSystemService(BATTERY_SERVICE);
            if (batteryManager != null) {
                int capacity = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (capacity > 0) return capacity;
            }
        } catch (Exception ignored) {}

        try {
            android.content.IntentFilter ifilter = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = registerReceiver(null, ifilter);
            if (batteryStatus != null) {
                int level = batteryStatus.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int scale = batteryStatus.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    return (int) ((level / (float) scale) * 100);
                }
            }
        } catch (Exception ignored) {}

        return 100;
    }

    private boolean isSosActiveState = false;

    private void updateLocationOnMap(double lat, double lng) {
        currentSeniorPoint = new GeoPoint(lat, lng);
        setupMapMarkers();

        if (!isFirstLocationReceived) {
            isFirstLocationReceived = true;
            seniorMapView.getController().animateTo(currentSeniorPoint);
            seniorMapView.getController().setZoom(17.5);
        }

        int battery = getRealBatteryLevel();
        if (tvSeniorInfo != null) {
            tvSeniorInfo.setText("Código: " + currentSenior.getLinkedCode() + " | Batería: " + battery + "%");
        }
        dbHelper.updateSeniorStatus(currentSenior.getId(), lat, lng, battery, isSosActiveState);

        // Send GPS telemetry without touching emergency status
        FirebaseManager.pushSeniorTelemetry(
                currentSenior.getLinkedCode(),
                currentSenior.getName(),
                lat, lng, battery, 0.0f
        );
    }

    private String getStreetAddress(double lat, double lng) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                return addr.getAddressLine(0);
            }
        } catch (IOException ignored) {}
        return "Coordenadas (" + String.format(Locale.US, "%.4f", lat) + ", " + String.format(Locale.US, "%.4f", lng) + ")";
    }

    private void triggerSosEmergency() {
        isSosActiveState = true;
        int battery = getRealBatteryLevel();
        dbHelper.updateSeniorStatus(currentSenior.getId(), currentSeniorPoint.getLatitude(), currentSeniorPoint.getLongitude(), battery, true);

        // Trigger SOS emergency in Firebase once
        FirebaseManager.triggerEmergency(currentSenior.getLinkedCode());

        speakText("Alerta de auxilio activada");
        new AlertDialog.Builder(this)
                .setTitle("🚨 ¡ALERTA SOS ACTIVADA!")
                .setMessage("Se ha enviado un aviso de emergencia inmediato a tu cuidador/a con tu ubicación exacta.")
                .setPositiveButton("Llamar Cuidador", (dialog, which) -> callCaregiver())
                .setNeutralButton("Cancelar Alerta", (dialog, which) -> cancelSosEmergency())
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void cancelSosEmergency() {
        isSosActiveState = false;
        FirebaseManager.clearEmergency(currentSenior.getLinkedCode());
        speakText("Alerta de auxilio cancelada");
        Toast.makeText(this, "Alerta SOS cancelada", Toast.LENGTH_SHORT).show();
    }

    private void callCaregiver() {
        String phone = currentSenior.getPhone();
        if (phone == null || phone.isEmpty()) phone = "+56912345678";

        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:" + phone));
        startActivity(intent);
    }

    private void checkLocationPermission() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_LOCATION);
        } else {
            startLocationUpdates();
        }
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_LOCATION);
            return;
        }

        Intent serviceIntent = new Intent(this, com.example.vita.services.LocationForegroundService.class);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        updateLocationOnMap(location.getLatitude(), location.getLongitude());
                    }
                });

        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(1500L)
                .build();
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_LOCATION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
            fetchFreshLocationAndCenter();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (seniorMapView != null) seniorMapView.onResume();
        if (fallDetectorManager != null) fallDetectorManager.startListening();
        startLocationUpdates();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (seniorMapView != null) seniorMapView.onPause();
        if (fallDetectorManager != null) fallDetectorManager.stopListening();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopReminderChecker();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }

    private final android.os.Handler reminderHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable reminderRunnable;
    private String lastTriggeredKey = "";

    private void startReminderChecker() {
        reminderRunnable = new Runnable() {
            @Override
            public void run() {
                checkActiveReminders();
                reminderHandler.postDelayed(this, 30000); // Check every 30 seconds
            }
        };
        reminderHandler.post(reminderRunnable);
    }

    private void stopReminderChecker() {
        if (reminderHandler != null && reminderRunnable != null) {
            reminderHandler.removeCallbacks(reminderRunnable);
        }
    }

    private void checkActiveReminders() {
        if (currentSenior == null || currentSenior.getLinkedCode() == null) return;

        String cleanCode = currentSenior.getLinkedCode().trim().replaceAll("[^a-zA-Z0-9-]", "").toUpperCase();
        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("rastreo")
                .child(cleanCode).child("recordatorios")
                .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        if (!snapshot.exists()) return;

                        java.util.Calendar cal = java.util.Calendar.getInstance();
                        int currentHour = cal.get(java.util.Calendar.HOUR_OF_DAY);
                        int currentMinute = cal.get(java.util.Calendar.MINUTE);

                        for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                            Boolean active = child.child("active").getValue(Boolean.class);
                            Long h = child.child("hour").getValue(Long.class);
                            Long m = child.child("minute").getValue(Long.class);
                            String title = child.child("title").getValue(String.class);
                            String id = child.child("id").getValue(String.class);

                            if (active != null && active && h != null && m != null && title != null) {
                                if (h.intValue() == currentHour && m.intValue() == currentMinute) {
                                    String key = id + "_" + currentHour + "_" + currentMinute;
                                    if (!key.equals(lastTriggeredKey)) {
                                        lastTriggeredKey = key;
                                        triggerReminderAlert(title, child.getRef());
                                    }
                                }
                            }
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
                });
    }

    private void triggerReminderAlert(String title, com.google.firebase.database.DatabaseReference ref) {
        String announcement = "Hola " + currentSenior.getName() + ", es hora de tomar tu " + title;
        speakText(announcement);

        new AlertDialog.Builder(this)
                .setTitle("💊 ¡Hora de tu Medicina!")
                .setMessage(announcement)
                .setPositiveButton("YA LA TOMÉ", (d, w) -> {
                    ref.child("lastTakenTimestamp").setValue(System.currentTimeMillis());
                    Toast.makeText(this, "¡Excelente! Registrado con éxito", Toast.LENGTH_SHORT).show();
                })
                .setCancelable(false)
                .show();
    }
}
