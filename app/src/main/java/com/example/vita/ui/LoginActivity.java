package com.example.vita.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.vita.R;
import com.example.vita.data.DatabaseHelper;
import com.example.vita.data.SessionManager;
import com.example.vita.data.model.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private MaterialButtonToggleGroup toggleRoleGroup;
    private MaterialButton btnRoleSenior, btnRoleCaregiver;
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin, btnQuickDemo;
    private TextView tvRegister;

    private DatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private String selectedRole = User.ROLE_SENIOR;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        dbHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);

        // Check if user is already logged in
        if (sessionManager.isLoggedIn()) {
            navigateByRole(sessionManager.getUserRole());
            return;
        }

        setContentView(R.layout.activity_login);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLoginLayout), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        initViews();
        setupListeners();
    }

    private void initViews() {
        toggleRoleGroup = findViewById(R.id.toggleRoleGroup);
        btnRoleSenior = findViewById(R.id.btnRoleSenior);
        btnRoleCaregiver = findViewById(R.id.btnRoleCaregiver);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnQuickDemo = findViewById(R.id.btnQuickDemo);
        tvRegister = findViewById(R.id.tvRegister);

        // Default role selection
        toggleRoleGroup.check(R.id.btnRoleSenior);
        updateRoleUI(User.ROLE_SENIOR);
    }

    private void setupListeners() {
        toggleRoleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btnRoleSenior) {
                    selectedRole = User.ROLE_SENIOR;
                } else if (checkedId == R.id.btnRoleCaregiver) {
                    selectedRole = User.ROLE_CAREGIVER;
                }
                updateRoleUI(selectedRole);
            }
        });

        btnLogin.setOnClickListener(v -> performLogin());

        btnQuickDemo.setOnClickListener(v -> performQuickDemoLogin());

        tvRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
    }

    private void updateRoleUI(String role) {
        if (User.ROLE_SENIOR.equalsIgnoreCase(role)) {
            etEmail.setText("abuelo@vita.com");
            etPassword.setText("1234");
            btnQuickDemo.setText(" Demo Rápida (Entrar como Abuelo Juan)");
        } else {
            etEmail.setText("maria@vita.com");
            etPassword.setText("1234");
            btnQuickDemo.setText(" Demo Rápida (Entrar como María Cuidadora)");
        }
    }

    private void performLogin() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Por favor ingresa correo y contraseña", Toast.LENGTH_SHORT).show();
            return;
        }

        User user = dbHelper.getUserByEmailAndPassword(email, password);
        if (user != null) {
            sessionManager.saveUserSession(user);
            Toast.makeText(this, "¡Bienvenido/a " + user.getName() + "!", Toast.LENGTH_SHORT).show();
            navigateByRole(user.getRole());
        } else {
            Toast.makeText(this, "Credenciales incorrectas. Verifica correo o contraseña.", Toast.LENGTH_LONG).show();
        }
    }

    private void performQuickDemoLogin() {
        String email = User.ROLE_SENIOR.equalsIgnoreCase(selectedRole) ? "abuelo@vita.com" : "maria@vita.com";
        User user = dbHelper.getUserByEmailAndPassword(email, "1234");
        if (user != null) {
            sessionManager.saveUserSession(user);
            Toast.makeText(this, "Ingresando como demo: " + user.getName(), Toast.LENGTH_SHORT).show();
            navigateByRole(user.getRole());
        } else {
            Toast.makeText(this, "Error cargando cuenta demo", Toast.LENGTH_SHORT).show();
        }
    }

    private void navigateByRole(String role) {
        Intent intent;
        if (User.ROLE_SENIOR.equalsIgnoreCase(role)) {
            intent = new Intent(this, SeniorMainActivity.class);
        } else {
            intent = new Intent(this, CaregiverMainActivity.class);
        }
        startActivity(intent);
        finish();
    }
}
