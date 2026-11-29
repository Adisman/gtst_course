package org.gtst.rewritekeyboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;

/** Setup screen: enable the keyboard, enter a Claude API key, and choose its look. */
public class SettingsActivity extends Activity {

    static final String[] MODELS = {"claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"};
    static final String[] HEIGHT_IDS = {"small", "medium", "large"};
    static final String[] HEIGHT_NAMES = {"Small", "Medium", "Large"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        findViewById(R.id.btn_enable).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        findViewById(R.id.btn_pick).setOnClickListener(v ->
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());

        // --- AI
        EditText apiKey = findViewById(R.id.api_key);
        apiKey.setText(Prefs.apiKey(this));
        Spinner model = findViewById(R.id.model);
        model.setAdapter(adapter(MODELS));
        model.setSelection(Math.max(Arrays.asList(MODELS).indexOf(Prefs.model(this)), 0));
        Button save = findViewById(R.id.btn_save);
        save.setOnClickListener(v -> {
            Prefs.save(this, apiKey.getText().toString(), (String) model.getSelectedItem());
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        });

        // --- Appearance (saved immediately)
        String[] themeNames = new String[KeyboardTheme.ALL.length];
        int themeIdx = 0;
        for (int i = 0; i < themeNames.length; i++) {
            themeNames[i] = KeyboardTheme.ALL[i].name;
            if (KeyboardTheme.ALL[i].id.equals(Prefs.theme(this))) themeIdx = i;
        }
        Spinner theme = findViewById(R.id.theme);
        theme.setAdapter(adapter(themeNames));
        theme.setSelection(themeIdx);
        theme.setOnItemSelectedListener(onSelect(pos -> {
            Prefs.sp(this).edit().putString(Prefs.KEY_THEME, KeyboardTheme.ALL[pos].id).apply();
            showPreview(KeyboardTheme.ALL[pos]);
        }));
        showPreview(KeyboardTheme.ALL[themeIdx]);

        String[] layoutNames = new String[KeyLayouts.ALL.length];
        int layoutIdx = 0;
        for (int i = 0; i < layoutNames.length; i++) {
            layoutNames[i] = KeyLayouts.ALL[i].name;
            if (KeyLayouts.ALL[i].id.equals(Prefs.layout(this))) layoutIdx = i;
        }
        Spinner layout = findViewById(R.id.layout);
        layout.setAdapter(adapter(layoutNames));
        layout.setSelection(layoutIdx);
        layout.setOnItemSelectedListener(onSelect(pos ->
                Prefs.sp(this).edit().putString(Prefs.KEY_LAYOUT, KeyLayouts.ALL[pos].id).apply()));

        Spinner height = findViewById(R.id.key_height);
        height.setAdapter(adapter(HEIGHT_NAMES));
        height.setSelection(Math.max(Arrays.asList(HEIGHT_IDS).indexOf(Prefs.keyHeight(this)), 0));
        height.setOnItemSelectedListener(onSelect(pos ->
                Prefs.sp(this).edit().putString(Prefs.KEY_HEIGHT, HEIGHT_IDS[pos]).apply()));

        CheckBox numberRow = findViewById(R.id.number_row);
        numberRow.setChecked(Prefs.numberRow(this));
        numberRow.setOnCheckedChangeListener((b, on) ->
                Prefs.sp(this).edit().putBoolean(Prefs.KEY_NUMBER_ROW, on).apply());

        CheckBox haptic = findViewById(R.id.haptic);
        haptic.setChecked(Prefs.haptic(this));
        haptic.setOnCheckedChangeListener((b, on) ->
                Prefs.sp(this).edit().putBoolean(Prefs.KEY_HAPTIC, on).apply());
    }

    private void showPreview(KeyboardTheme t) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout preview = findViewById(R.id.theme_preview);
        preview.setBackgroundColor(t.background);
        String[] labels = {"A", "b", "c", "⇧", "⏎"};
        for (int i = 0; i < preview.getChildCount() && i < labels.length; i++) {
            TextView k = (TextView) preview.getChildAt(i);
            k.setText(labels[i]);
            boolean enter = i == 4, special = i == 3;
            k.setBackground(enter ? t.accentBackground(d, 6)
                    : special ? t.specialKeyBackground(d) : t.keyBackground(d));
            k.setTextColor(enter ? t.accentText : t.keyText);
        }
    }

    private ArrayAdapter<String> adapter(String[] items) {
        return new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
    }

    private interface OnPick { void pick(int position); }

    private static AdapterView.OnItemSelectedListener onSelect(OnPick p) {
        return new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                p.pick(position);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        };
    }
}
