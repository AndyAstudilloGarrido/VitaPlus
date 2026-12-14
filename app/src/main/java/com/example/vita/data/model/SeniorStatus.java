package com.example.vita.data.model;

public class SeniorStatus {
    private long userId;
    private double currentLat;
    private double currentLng;
    private int batteryLevel;
    private boolean isSosActive;
    private long lastUpdated;

    public SeniorStatus() {}

    public SeniorStatus(long userId, double currentLat, double currentLng, int batteryLevel, boolean isSosActive, long lastUpdated) {
        this.userId = userId;
        this.currentLat = currentLat;
        this.currentLng = currentLng;
        this.batteryLevel = batteryLevel;
        this.isSosActive = isSosActive;
        this.lastUpdated = lastUpdated;
    }

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }

    public double getCurrentLat() { return currentLat; }
    public void setCurrentLat(double currentLat) { this.currentLat = currentLat; }

    public double getCurrentLng() { return currentLng; }
    public void setCurrentLng(double currentLng) { this.currentLng = currentLng; }

    public int getBatteryLevel() { return batteryLevel; }
    public void setBatteryLevel(int batteryLevel) { this.batteryLevel = batteryLevel; }

    public boolean isSosActive() { return isSosActive; }
    public void setSosActive(boolean sosActive) { isSosActive = sosActive; }

    public long getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(long lastUpdated) { this.lastUpdated = lastUpdated; }
}
