package org.gtst.rewritekeyboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

/** Setup screen: enable the keyboard, pick it, and enter a Claude API key. */
public class SettingsActivity extends Activity {

    static final String[] MODELS = {
            "claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        EditText apiKey = findViewById(R.id.api_key);
        Spinner model = findViewById(R.id.model);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, MODELS);
        model.setAdapter(adapter);

        apiKey.setText(Prefs.apiKey(this));
        int idx = java.util.Arrays.asList(MODELS).indexOf(Prefs.model(this));
        model.setSelection(Math.max(idx, 0));

        Button enable = findViewById(R.id.btn_enable);
        enable.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));

        Button pick = findViewById(R.id.btn_pick);
        pick.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showInputMethodPicker();
        });

        Button save = findViewById(R.id.btn_save);
        save.setOnClickListener(v -> {
            Prefs.save(this, apiKey.getText().toString(), (String) model.getSelectedItem());
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        });
    }
}
