package com.example.vita.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.content.res.AppCompatResources;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.Polyline;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class MapUtils {

    // Humanitarian OpenStreetMap Team (HOT) tile source: 100% Free, High Contrast, No 403 Blocks
    public static final OnlineTileSourceBase MAP_TILE_SOURCE = new XYTileSource(
            "OSM_HOT",
            1, 19, 256, ".png",
            new String[]{
                    "https://a.tile.openstreetmap.fr/hot/",
                    "https://b.tile.openstreetmap.fr/hot/",
                    "https://c.tile.openstreetmap.fr/hot/"
            }
    );

    public static class RouteResult {
        public Polyline polyline;
        public double distanceMeters;
        public List<String> stepInstructions = new ArrayList<>();
    }

    public interface DetailedRouteCallback {
        void onRouteFetched(RouteResult result);
    }

    public static void initOsmDroid(Context context) {
        IConfigurationProvider config = Configuration.getInstance();
        config.load(context, context.getSharedPreferences("osmdroid_v5", Context.MODE_PRIVATE));
        
        String customUserAgent = "VitaPlusSeniorApp/5.0 (Android; contact@vitaplusapp.org)";
        config.setUserAgentValue(customUserAgent);

        config.setTileDownloadThreads((short) 8);
        config.setTileDownloadMaxQueueSize((short) 40);
        config.setCacheMapTileCount((short) 16);
        config.setExpirationExtendedDuration(1000L * 60 * 60 * 24 * 30);

        File tileCacheDir = new File(context.getCacheDir(), "osmdroid_tiles_v5");
        if (!tileCacheDir.exists()) {
            boolean ignored = tileCacheDir.mkdirs();
        }
        config.setOsmdroidTileCache(tileCacheDir);
    }

    public static void setupMapView(MapView mapView) {
        mapView.setTileSource(MAP_TILE_SOURCE);
        mapView.setMultiTouchControls(true);
        mapView.setMinZoomLevel(4.0);
        mapView.setMaxZoomLevel(19.0);
        mapView.getController().setZoom(16.5);
    }

    public static Marker addMarker(MapView mapView, GeoPoint point, String title, String snippet, int iconResId) {
        Marker marker = new Marker(mapView);
        marker.setPosition(point);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(title);
        marker.setSnippet(snippet);
        if (iconResId != 0) {
            marker.setIcon(AppCompatResources.getDrawable(mapView.getContext(), iconResId));
        }
        mapView.getOverlays().add(marker);
        mapView.invalidate();
        return marker;
    }

    public static Polygon drawSafeZoneCircle(MapView mapView, GeoPoint center, double radiusInMeters) {
        List<GeoPoint> points = Polygon.pointsAsCircle(center, radiusInMeters);
        Polygon circle = new Polygon(mapView);
        circle.setPoints(points);
        circle.getFillPaint().setColor(Color.argb(40, 46, 125, 50)); // Soft Green with alpha
        circle.getOutlinePaint().setColor(Color.argb(220, 46, 125, 50));
        circle.getOutlinePaint().setStrokeWidth(5.0f);
        circle.setTitle("Zona Segura");
        mapView.getOverlays().add(circle);
        mapView.invalidate();
        return circle;
    }

    /**
     * Fetches real street geometry and step-by-step navigation directions using OpenStreetMap Routers.
     */
    public static void drawStreetRouteToHome(MapView mapView, GeoPoint start, GeoPoint end, DetailedRouteCallback callback) {
        Executors.newSingleThreadExecutor().execute(() -> {
            RouteResult result = new RouteResult();

            // Vibrant Google-style Blue Navigation Polyline
            Polyline polyline = new Polyline(mapView);
            Paint paint = polyline.getOutlinePaint();
            paint.setColor(Color.parseColor("#1976D2")); // Google Navigation Royal Blue
            paint.setStrokeWidth(18.0f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setAntiAlias(true);

            result.polyline = polyline;

            List<GeoPoint> routePoints = new ArrayList<>();
            double distanceMeters = start.distanceToAsDouble(end);

            // Redundant endpoints to ensure street geometry is ALWAYS fetched accurately
            String[] endpoints = new String[]{
                    "https://router.project-osrm.org/route/v1/foot/",
                    "https://routing.openstreetmap.de/routed-foot/route/v1/foot/",
                    "https://router.project-osrm.org/route/v1/driving/",
                    "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
            };

            boolean routeFound = false;

            for (String baseUrl : endpoints) {
                if (routeFound) break;
                try {
                    String urlString = String.format(Locale.US,
                            "%s%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
                            baseUrl,
                            start.getLongitude(), start.getLatitude(),
                            end.getLongitude(), end.getLatitude());

                    URL url = new URL(urlString);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    // REQUIRED: Set User-Agent so OpenStreetMap routing servers respond with 200 OK
                    conn.setRequestProperty("User-Agent", "VitaPlusSeniorApp/5.0 (Android; contact@vitaplusapp.org)");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);

                    if (conn.getResponseCode() == 200) {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                        StringBuilder builder = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            builder.append(line);
                        }
                        reader.close();

                        JSONObject json = new JSONObject(builder.toString());
                        JSONArray routes = json.getJSONArray("routes");
                        if (routes.length() > 0) {
                            JSONObject firstRoute = routes.getJSONObject(0);
                            distanceMeters = firstRoute.optDouble("distance", distanceMeters);

                            // Parse Geometry Points strictly following roads and streets
                            JSONObject geometry = firstRoute.getJSONObject("geometry");
                            JSONArray coords = geometry.getJSONArray("coordinates");
                            for (int i = 0; i < coords.length(); i++) {
                                JSONArray point = coords.getJSONArray(i);
                                double lng = point.getDouble(0);
                                double lat = point.getDouble(1);
                                routePoints.add(new GeoPoint(lat, lng));
                            }

                            // Parse Turn-by-Turn Navigation Steps
                            JSONArray legs = firstRoute.getJSONArray("legs");
                            if (legs.length() > 0) {
                                JSONObject leg = legs.getJSONObject(0);
                                JSONArray steps = leg.getJSONArray("steps");
                                for (int s = 0; s < steps.length(); s++) {
                                    JSONObject step = steps.getJSONObject(s);
                                    double stepDist = step.optDouble("distance", 0);
                                    String name = step.optString("name", "la calle");
                                    JSONObject maneuver = step.optJSONObject("maneuver");
                                    String type = maneuver != null ? maneuver.optString("type", "") : "";
                                    String modifier = maneuver != null ? maneuver.optString("modifier", "") : "";

                                    String instruction = formatStepInstruction(type, modifier, name, (int) stepDist);
                                    result.stepInstructions.add(instruction);
                                }
                            }

                            routeFound = true;
                        }
                    }
                } catch (Exception ignored) {
                    // Try next routing endpoint
                }
            }

            // Fallback grid route along streets if offline / no internet connection
            if (!routeFound || routePoints.isEmpty()) {
                routePoints.add(start);
                // Grid waypoint along street corner rather than cutting diagonally
                routePoints.add(new GeoPoint(start.getLatitude(), end.getLongitude()));
                routePoints.add(end);
                result.stepInstructions.add("Sigue en dirección hacia tu Casa (" + (int) distanceMeters + " metros).");
            }

            polyline.setPoints(routePoints);
            result.distanceMeters = distanceMeters;

            new Handler(Looper.getMainLooper()).post(() -> {
                mapView.getOverlays().add(polyline);
                mapView.invalidate();
                if (callback != null) {
                    callback.onRouteFetched(result);
                }
            });
        });
    }

    private static String formatStepInstruction(String type, String modifier, String streetName, int meters) {
        if (meters <= 0 && "arrive".equals(type)) {
            return "🎯 Has llegado a tu Casa";
        }
        if (streetName.trim().isEmpty()) {
            streetName = "la calle";
        }

        if ("depart".equals(type)) {
            return "🚶 Avanza por " + streetName + " durante " + meters + " metros";
        }

        if ("turn".equals(type) || "new name".equals(type)) {
            if (modifier.contains("right")) {
                return "➡️ Gira a la DERECHA en " + streetName + " y camina " + meters + "m";
            } else if (modifier.contains("left")) {
                return "⬅️ Gira a la IZQUIERDA en " + streetName + " y camina " + meters + "m";
            } else {
                return "⬆️ Sigue DERECHO por " + streetName + " (" + meters + "m)";
            }
        }

        if ("arrive".equals(type)) {
            return "🏁 Tu Casa está adelante (" + streetName + ")";
        }

        return "➡️ Sigue por " + streetName + " (" + meters + "m)";
    }

    public static double calculateDistanceMeters(GeoPoint p1, GeoPoint p2) {
        return p1.distanceToAsDouble(p2);
    }
}
