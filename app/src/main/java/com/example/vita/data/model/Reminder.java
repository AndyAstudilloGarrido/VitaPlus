package com.example.vita.data.model;

public class Reminder {
    private String id;
    private String title;
    private int hour;
    private int minute;
    private boolean active;
    private long lastTakenTimestamp;

    public Reminder() {}

    public Reminder(String id, String title, int hour, int minute, boolean active) {
        this.id = id;
        this.title = title;
        this.hour = hour;
        this.minute = minute;
        this.active = active;
        this.lastTakenTimestamp = 0;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public int getHour() { return hour; }
    public void setHour(int hour) { this.hour = hour; }

    public int getMinute() { return minute; }
    public void setMinute(int minute) { this.minute = minute; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public long getLastTakenTimestamp() { return lastTakenTimestamp; }
    public void setLastTakenTimestamp(long lastTakenTimestamp) { this.lastTakenTimestamp = lastTakenTimestamp; }
}
