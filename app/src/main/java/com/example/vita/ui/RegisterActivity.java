package com.example.vita.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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
import com.google.android.material.textfield.TextInputLayout;

import java.util.Random;

public class RegisterActivity extends AppCompatActivity {

    private MaterialButtonToggleGroup toggleRegisterRoleGroup;
    private TextInputEditText etRegName, etRegEmail, etRegPassword, etRegPhone, etRegCode, etRegAddress;
    private TextInputLayout tilHomeAddress;
    private MaterialButton btnDoRegister;
    private TextView tvLoginLink;

    private DatabaseHelper dbHelper;
    private SessionManager sessionManager;
    private String selectedRole = User.ROLE_SENIOR;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootRegisterLayout), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        dbHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
    }

    private void initViews() {
        toggleRegisterRoleGroup = findViewById(R.id.toggleRegisterRoleGroup);
        etRegName = findViewById(R.id.etRegName);
        etRegEmail = findViewById(R.id.etRegEmail);
        etRegPassword = findViewById(R.id.etRegPassword);
        etRegPhone = findViewById(R.id.etRegPhone);
        etRegCode = findViewById(R.id.etRegCode);
        etRegAddress = findViewById(R.id.etRegAddress);
        tilHomeAddress = findViewById(R.id.tilHomeAddress);
        btnDoRegister = findViewById(R.id.btnDoRegister);
        tvLoginLink = findViewById(R.id.tvLoginLink);

        toggleRegisterRoleGroup.check(R.id.btnRegSenior);
        updateRoleFields(User.ROLE_SENIOR);
    }

    private void setupListeners() {
        toggleRegisterRoleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btnRegSenior) {
                    selectedRole = User.ROLE_SENIOR;
                } else if (checkedId == R.id.btnRegCaregiver) {
                    selectedRole = User.ROLE_CAREGIVER;
                }
                updateRoleFields(selectedRole);
            }
        });

        btnDoRegister.setOnClickListener(v -> performRegister());

        tvLoginLink.setOnClickListener(v -> finish());
    }

    private void updateRoleFields(String role) {
        if (User.ROLE_SENIOR.equalsIgnoreCase(role)) {
            tilHomeAddress.setVisibility(View.VISIBLE);
            etRegCode.setText("VITA-" + (100 + new Random().nextInt(899)));
        } else {
            tilHomeAddress.setVisibility(View.GONE);
            etRegCode.setText("");
            etRegCode.setHint("Código del Abuelo a vincular (ej. VITA-101)");
        }
    }

    private void performRegister() {
        String name = getText(etRegName);
        String email = getText(etRegEmail);
        String password = getText(etRegPassword);
        String phone = getText(etRegPhone);
        String code = getText(etRegCode);
        String address = getText(etRegAddress);

        if (name.isEmpty() || email.isEmpty() || password.isEmpty() || code.isEmpty()) {
            Toast.makeText(this, "Por favor completa los campos obligatorios", Toast.LENGTH_SHORT).show();
            return;
        }

        User newUser = new User(
                0, name, email, password, selectedRole, code,
                address.isEmpty() ? "Plaza Principal" : address,
                -33.4372, -70.6506, phone
        );

        long id = dbHelper.insertUser(newUser);
        if (id != -1) {
            newUser.setId(id);
            sessionManager.saveUserSession(newUser);
            Toast.makeText(this, "¡Cuenta creada exitosamente!", Toast.LENGTH_SHORT).show();

            Intent intent;
            if (User.ROLE_SENIOR.equalsIgnoreCase(selectedRole)) {
                intent = new Intent(this, SeniorMainActivity.class);
            } else {
                intent = new Intent(this, CaregiverMainActivity.class);
            }
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        } else {
            Toast.makeText(this, "Error al registrar. El correo ya podría estar en uso.", Toast.LENGTH_LONG).show();
        }
    }

    private String getText(TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
