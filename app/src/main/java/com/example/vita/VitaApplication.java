package com.example.vita;

import android.app.Application;

import com.example.vita.utils.MapUtils;
import com.google.firebase.FirebaseApp;

public class VitaApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        MapUtils.initOsmDroid(this);
        try {
            FirebaseApp.initializeApp(this);
        } catch (Exception ignored) {}
    }
}
