package com.example.vita.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.vita.data.model.SeniorStatus;
import com.example.vita.data.model.User;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "vita_plus.db";
    private static final int DATABASE_VERSION = 2;

    // Table Users
    private static final String TABLE_USERS = "users";
    private static final String COLUMN_ID = "id";
    private static final String COLUMN_NAME = "name";
    private static final String COLUMN_EMAIL = "email";
    private static final String COLUMN_PASSWORD = "password";
    private static final String COLUMN_ROLE = "role";
    private static final String COLUMN_LINKED_CODE = "linked_code";
    private static final String COLUMN_HOME_ADDRESS = "home_address";
    private static final String COLUMN_HOME_LAT = "home_lat";
    private static final String COLUMN_HOME_LNG = "home_lng";
    private static final String COLUMN_PHONE = "phone";

    // Table Senior Status
    private static final String TABLE_SENIOR_STATUS = "senior_status";
    private static final String COLUMN_STATUS_USER_ID = "user_id";
    private static final String COLUMN_LAT = "current_lat";
    private static final String COLUMN_LNG = "current_lng";
    private static final String COLUMN_BATTERY = "battery_level";
    private static final String COLUMN_IS_SOS = "is_sos_active";
    private static final String COLUMN_LAST_UPDATED = "last_updated";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String CREATE_USERS_TABLE = "CREATE TABLE " + TABLE_USERS + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_NAME + " TEXT, "
                + COLUMN_EMAIL + " TEXT UNIQUE, "
                + COLUMN_PASSWORD + " TEXT, "
                + COLUMN_ROLE + " TEXT, "
                + COLUMN_LINKED_CODE + " TEXT, "
                + COLUMN_HOME_ADDRESS + " TEXT, "
                + COLUMN_HOME_LAT + " REAL, "
                + COLUMN_HOME_LNG + " REAL, "
                + COLUMN_PHONE + " TEXT)";

        String CREATE_STATUS_TABLE = "CREATE TABLE " + TABLE_SENIOR_STATUS + " ("
                + COLUMN_STATUS_USER_ID + " INTEGER PRIMARY KEY, "
                + COLUMN_LAT + " REAL, "
                + COLUMN_LNG + " REAL, "
                + COLUMN_BATTERY + " INTEGER, "
                + COLUMN_IS_SOS + " INTEGER, "
                + COLUMN_LAST_UPDATED + " INTEGER)";

        db.execSQL(CREATE_USERS_TABLE);
        db.execSQL(CREATE_STATUS_TABLE);

        // Pre-seed Demo Data for instant testing
        seedInitialData(db);
    }

    private void seedInitialData(SQLiteDatabase db) {
        // 1. Abuelo Juan (Senior)
        ContentValues seniorValues = new ContentValues();
        seniorValues.put(COLUMN_NAME, "Abuelo Juan");
        seniorValues.put(COLUMN_EMAIL, "abuelo@vita.com");
        seniorValues.put(COLUMN_PASSWORD, "1234");
        seniorValues.put(COLUMN_ROLE, User.ROLE_SENIOR);
        seniorValues.put(COLUMN_LINKED_CODE, "VITA-101");
        seniorValues.put(COLUMN_HOME_ADDRESS, "");
        seniorValues.put(COLUMN_HOME_LAT, 0.0);
        seniorValues.put(COLUMN_HOME_LNG, 0.0);
        seniorValues.put(COLUMN_PHONE, "+56912345678");
        long seniorId = db.insert(TABLE_USERS, null, seniorValues);

        // Initial status for Abuelo Juan (SOS OFF by default)
        ContentValues statusValues = new ContentValues();
        statusValues.put(COLUMN_STATUS_USER_ID, seniorId);
        statusValues.put(COLUMN_LAT, 0.0);
        statusValues.put(COLUMN_LNG, 0.0);
        statusValues.put(COLUMN_BATTERY, 100);
        statusValues.put(COLUMN_IS_SOS, 0);
        statusValues.put(COLUMN_LAST_UPDATED, System.currentTimeMillis());
        db.insert(TABLE_SENIOR_STATUS, null, statusValues);

        // 2. María Cuidadora (Caregiver linked to VITA-101)
        ContentValues caregiverValues = new ContentValues();
        caregiverValues.put(COLUMN_NAME, "María (Cuidadora)");
        caregiverValues.put(COLUMN_EMAIL, "maria@vita.com");
        caregiverValues.put(COLUMN_PASSWORD, "1234");
        caregiverValues.put(COLUMN_ROLE, User.ROLE_CAREGIVER);
        caregiverValues.put(COLUMN_LINKED_CODE, "VITA-101");
        caregiverValues.put(COLUMN_HOME_ADDRESS, "");
        caregiverValues.put(COLUMN_HOME_LAT, 0.0);
        caregiverValues.put(COLUMN_HOME_LNG, 0.0);
        caregiverValues.put(COLUMN_PHONE, "+56987654321");
        db.insert(TABLE_USERS, null, caregiverValues);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SENIOR_STATUS);
        onCreate(db);
    }

    public long insertUser(User user) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_NAME, user.getName());
        values.put(COLUMN_EMAIL, user.getEmail());
        values.put(COLUMN_PASSWORD, user.getPassword());
        values.put(COLUMN_ROLE, user.getRole());
        values.put(COLUMN_LINKED_CODE, user.getLinkedCode());
        values.put(COLUMN_HOME_ADDRESS, user.getHomeAddress());
        values.put(COLUMN_HOME_LAT, user.getHomeLat());
        values.put(COLUMN_HOME_LNG, user.getHomeLng());
        values.put(COLUMN_PHONE, user.getPhone());

        long userId = db.insert(TABLE_USERS, null, values);
        if (userId != -1 && User.ROLE_SENIOR.equalsIgnoreCase(user.getRole())) {
            // Create initial status record
            ContentValues status = new ContentValues();
            status.put(COLUMN_STATUS_USER_ID, userId);
            status.put(COLUMN_LAT, user.getHomeLat() != 0 ? user.getHomeLat() : -33.4372);
            status.put(COLUMN_LNG, user.getHomeLng() != 0 ? user.getHomeLng() : -70.6506);
            status.put(COLUMN_BATTERY, 100);
            status.put(COLUMN_IS_SOS, 0);
            status.put(COLUMN_LAST_UPDATED, System.currentTimeMillis());
            db.insert(TABLE_SENIOR_STATUS, null, status);
        }
        return userId;
    }

    public User getUserByEmailAndPassword(String email, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, null,
                COLUMN_EMAIL + "=? AND " + COLUMN_PASSWORD + "=?",
                new String[]{email, password}, null, null, null);

        User user = null;
        if (cursor != null && cursor.moveToFirst()) {
            user = cursorToUser(cursor);
            cursor.close();
        }
        return user;
    }

    public User getUserById(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, null,
                COLUMN_ID + "=?",
                new String[]{String.valueOf(userId)}, null, null, null);

        User user = null;
        if (cursor != null && cursor.moveToFirst()) {
            user = cursorToUser(cursor);
            cursor.close();
        }
        return user;
    }

    public User getSeniorByLinkedCode(String code) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS, null,
                COLUMN_LINKED_CODE + "=? AND " + COLUMN_ROLE + "=?",
                new String[]{code, User.ROLE_SENIOR}, null, null, null);

        User user = null;
        if (cursor != null && cursor.moveToFirst()) {
            user = cursorToUser(cursor);
            cursor.close();
        }
        return user;
    }

    public void updateUserHome(long userId, String address, double lat, double lng) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_HOME_ADDRESS, address);
        values.put(COLUMN_HOME_LAT, lat);
        values.put(COLUMN_HOME_LNG, lng);
        db.update(TABLE_USERS, values, COLUMN_ID + "=?", new String[]{String.valueOf(userId)});
    }

    public void updateSeniorStatus(long userId, double lat, double lng, int battery, boolean sos) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_LAT, lat);
        values.put(COLUMN_LNG, lng);
        values.put(COLUMN_BATTERY, battery);
        values.put(COLUMN_IS_SOS, sos ? 1 : 0);
        values.put(COLUMN_LAST_UPDATED, System.currentTimeMillis());

        int rows = db.update(TABLE_SENIOR_STATUS, values, COLUMN_STATUS_USER_ID + "=?", new String[]{String.valueOf(userId)});
        if (rows == 0) {
            values.put(COLUMN_STATUS_USER_ID, userId);
            db.insert(TABLE_SENIOR_STATUS, null, values);
        }
    }

    public SeniorStatus getSeniorStatus(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_SENIOR_STATUS, null,
                COLUMN_STATUS_USER_ID + "=?",
                new String[]{String.valueOf(userId)}, null, null, null);

        SeniorStatus status = null;
        if (cursor != null && cursor.moveToFirst()) {
            status = new SeniorStatus(
                    cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_STATUS_USER_ID)),
                    cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LAT)),
                    cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_LNG)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_BATTERY)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_IS_SOS)) == 1,
                    cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_LAST_UPDATED))
            );
            cursor.close();
        }
        return status;
    }

    private User cursorToUser(Cursor cursor) {
        return new User(
                cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EMAIL)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PASSWORD)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ROLE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_LINKED_CODE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_HOME_ADDRESS)),
                cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_HOME_LAT)),
                cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_HOME_LNG)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PHONE))
        );
    }
}
