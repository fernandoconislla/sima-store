package com.simastore.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.local.PinHasher;
import com.simastore.data.local.PinRepository;

public class PinActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "extra_mode";
    public static final String EXTRA_USER_ID = "extra_user_id";
    public static final String MODE_SETUP = "SETUP";
    public static final String MODE_VERIFY = "VERIFY";

    private TextView tvPinTitle;
    private TextView tvPinSubtitle;
    private EditText etPin;
    private TextView[] digitBoxes;
    private TextView tvPinError;

    private PinRepository pinRepository;
    private int userId;
    private String mode;
    private String firstEnteredPin;
    private boolean confirmingSetup = false;

    // Retain the setup draft in memory only during configuration changes.
    private static final class PendingPinSetup {
        final int userId;
        final String firstPin;

        PendingPinSetup(int userId, String firstPin) {
            this.userId = userId;
            this.firstPin = firstPin;
        }
    }

    @Override
    public Object onRetainCustomNonConfigurationInstance() {
        if (MODE_SETUP.equals(mode) && confirmingSetup
                && PinHasher.isValidPin(firstEnteredPin)) {
            return new PendingPinSetup(userId, firstEnteredPin);
        }
        return null;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pin);
        InsetsHelper.applySystemBarPadding(findViewById(android.R.id.content));

        userId = getIntent().getIntExtra(EXTRA_USER_ID, -1);
        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (userId <= 0 || (!MODE_SETUP.equals(mode) && !MODE_VERIFY.equals(mode))) {
            finish();
            return;
        }

        pinRepository = new PinRepository(this);

        Object retained = getLastCustomNonConfigurationInstance();
        if (MODE_SETUP.equals(mode) && retained instanceof PendingPinSetup) {
            PendingPinSetup setup = (PendingPinSetup) retained;
            if (setup.userId == userId && PinHasher.isValidPin(setup.firstPin)) {
                firstEnteredPin = setup.firstPin;
                confirmingSetup = true;
            }
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        tvPinTitle = findViewById(R.id.tvPinTitle);
        tvPinSubtitle = findViewById(R.id.tvPinSubtitle);
        etPin = findViewById(R.id.etPin);
        tvPinError = findViewById(R.id.tvPinError);
        MaterialButton btnPinSubmit = findViewById(R.id.btnPinSubmit);
        View pinInputContainer = findViewById(R.id.pinInputContainer);

        digitBoxes = new TextView[]{
                findViewById(R.id.tvPinDigit1),
                findViewById(R.id.tvPinDigit2),
                findViewById(R.id.tvPinDigit3),
                findViewById(R.id.tvPinDigit4)
        };

        btnBack.setOnClickListener(v -> finish());
        pinInputContainer.setOnClickListener(v -> focusPinInput());

        etPin.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateDigitBoxes(s != null ? s.toString() : "");
                tvPinError.setVisibility(View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        etPin.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                handleSubmit();
                return true;
            }
            return false;
        });

        btnPinSubmit.setOnClickListener(v -> handleSubmit());

        updateHeaderText();
        updateDigitBoxes("");
        focusPinInput();
    }

    private void updateHeaderText() {
        if (MODE_SETUP.equals(mode)) {
            if (confirmingSetup) {
                tvPinTitle.setText(R.string.pin_confirm_title);
                tvPinSubtitle.setText(R.string.pin_confirm_subtitle);
            } else {
                tvPinTitle.setText(R.string.pin_setup_title);
                tvPinSubtitle.setText(R.string.pin_setup_subtitle);
            }
        } else {
            tvPinTitle.setText(R.string.pin_verify_title);
            tvPinSubtitle.setText(R.string.pin_verify_subtitle);
        }
    }

    private void updateDigitBoxes(String value) {
        for (int i = 0; i < digitBoxes.length; i++) {
            boolean filled = i < value.length();
            digitBoxes[i].setText(filled ? "•" : "");
            digitBoxes[i].setBackgroundResource(
                    filled ? R.drawable.bg_pin_box_filled : R.drawable.bg_pin_box
            );
        }
    }

    private void handleSubmit() {
        String pin = etPin.getText() != null ? etPin.getText().toString() : "";
        if (!PinHasher.isValidPin(pin)) {
            showError(getString(R.string.pin_error_length));
            return;
        }

        if (MODE_SETUP.equals(mode)) {
            if (!confirmingSetup) {
                firstEnteredPin = pin;
                confirmingSetup = true;
                etPin.setText("");
                updateHeaderText();
                focusPinInput();
            } else {
                if (!pin.equals(firstEnteredPin)) {
                    firstEnteredPin = null;
                    confirmingSetup = false;
                    etPin.setText("");
                    updateHeaderText();
                    showError(getString(R.string.pin_error_mismatch));
                    focusPinInput();
                } else {
                    pinRepository.savePin(userId, pin);
                    setResult(RESULT_OK);
                    finish();
                }
            }
        } else {
            if (pinRepository.verifyPin(userId, pin)) {
                setResult(RESULT_OK);
                finish();
            } else {
                etPin.setText("");
                showError(getString(R.string.pin_error_invalid));
                focusPinInput();
            }
        }
    }

    private void showError(String msg) {
        tvPinError.setText(msg);
        tvPinError.setVisibility(View.VISIBLE);
    }

    private void focusPinInput() {
        etPin.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(etPin, 0);
        }
    }
}
