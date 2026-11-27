package org.gtst.rewritekeyboard;

import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A QWERTY keyboard with an AI writing toolbar. Toolbar actions rewrite the
 * selected text, or the whole field when nothing is selected.
 */
public class KeyboardService extends InputMethodService {

    private static final String[][] LETTERS = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"},
            {"?123", ",", "SPACE", ".", "ENTER"},
    };
    private static final String[][] SYMBOLS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"@", "#", "$", "%", "&", "-", "+", "(", ")"},
            {"*", "\"", "'", ":", ";", "!", "?", "/", "DEL"},
            {"ABC", ",", "SPACE", ".", "ENTER"},
    };

    private enum Shift { OFF, ONCE, LOCK }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout root;
    private LinearLayout keyRows;
    private TextView status;
    private Button undoButton;
    private boolean symbols;
    private Shift shift = Shift.OFF;
    private long lastShiftTap;

    // State for undoing the last AI rewrite.
    private String undoOriginal;
    private String undoReplacement;
    private boolean busy;

    @Override
    public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#1F2329"));
        root.setPadding(dp(3), dp(4), dp(3), dp(6));

        root.addView(buildToolbar());

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#B8C0CC"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setPadding(dp(8), 0, dp(8), dp(2));
        status.setVisibility(View.GONE);
        root.addView(status);

        keyRows = new LinearLayout(this);
        keyRows.setOrientation(LinearLayout.VERTICAL);
        root.addView(keyRows);
        renderKeys();
        return root;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        if (!restarting) {
            undoOriginal = null;
            undoReplacement = null;
        }
        int cls = attribute.inputType & InputType.TYPE_MASK_CLASS;
        symbols = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        renderKeys();
        updateUndo();
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- toolbar

    private View buildToolbar() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(0, 0, 0, dp(4));
        for (RewriteMode mode : RewriteMode.values()) {
            Button b = chip(mode.label);
            b.setOnClickListener(v -> runRewrite(mode));
            bar.addView(b);
        }
        undoButton = chip("Undo");
        undoButton.setOnClickListener(v -> undoRewrite());
        bar.addView(undoButton);
        scroll.addView(bar);
        return scroll;
    }

    private Button chip(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(Color.WHITE);
        b.setBackgroundResource(R.drawable.chip_bg);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void showStatus(String text) {
        if (status == null) return;
        status.setText(text);
        status.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }

    private void updateUndo() {
        if (undoButton != null) {
            undoButton.setVisibility(undoOriginal != null ? View.VISIBLE : View.GONE);
        }
    }

    // ------------------------------------------------------------- AI actions

    private void runRewrite(RewriteMode mode) {
        if (busy) return;
        String key = Prefs.apiKey(this);
        if (key.isEmpty()) {
            showStatus("Add your Claude API key in the Rewrite Keyboard app first.");
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

        CharSequence selected = ic.getSelectedText(0);
        final boolean useSelection = selected != null && selected.length() > 0;
        final String source;
        if (useSelection) {
            source = selected.toString();
        } else {
            ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
            source = (et != null && et.text != null) ? et.text.toString() : "";
        }
        if (source.trim().isEmpty()) {
            showStatus("Type or select some text first.");
            return;
        }

        busy = true;
        showStatus(mode.label + "…");
        final String model = Prefs.model(this);
        executor.execute(() -> {
            String result = null;
            String error = null;
            try {
                result = new AiWriter(key, model).rewrite(source, mode);
            } catch (AiWriter.AiException e) {
                error = e.getMessage();
            } catch (RuntimeException e) {
                error = "Unexpected error: " + e.getClass().getSimpleName();
            }
            final String r = result;
            final String err = error;
            main.post(() -> {
                busy = false;
                if (err != null) {
                    showStatus(err);
                    return;
                }
                applyReplacement(source, r, useSelection);
                showStatus(null);
            });
        });
    }

    private void applyReplacement(String original, String replacement, boolean selectionOnly) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        if (!selectionOnly) {
            selectAll(ic);
        }
        ic.commitText(replacement, 1);
        ic.endBatchEdit();
        undoOriginal = original;
        undoReplacement = replacement;
        updateUndo();
    }

    private void undoRewrite() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || undoOriginal == null) return;
        ic.beginBatchEdit();
        // Select the replacement we inserted (it ends at the cursor) and restore the original.
        CharSequence before = ic.getTextBeforeCursor(undoReplacement.length(), 0);
        if (before != null && before.toString().equals(undoReplacement)) {
            ic.deleteSurroundingText(undoReplacement.length(), 0);
            ic.commitText(undoOriginal, 1);
        }
        ic.endBatchEdit();
        undoOriginal = null;
        undoReplacement = null;
        updateUndo();
    }

    private static void selectAll(InputConnection ic) {
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        int len = (et != null && et.text != null) ? et.text.length() : 0;
        ic.setSelection(0, len);
    }

    // ------------------------------------------------------------------- keys

    private void renderKeys() {
        if (keyRows == null) return;
        keyRows.removeAllViews();
        String[][] layout = symbols ? SYMBOLS : LETTERS;
        for (String[] row : layout) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER);
            for (String k : row) {
                r.addView(makeKey(k));
            }
            keyRows.addView(r, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        }
    }

    private View makeKey(String key) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, key.length() == 1 ? 20 : 14);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        float weight = 1f;
        boolean special = false;
        switch (key) {
            case "SHIFT":
                b.setText(shift == Shift.LOCK ? "⇪" : "⇧");
                special = true; weight = 1.5f; break;
            case "DEL":
                b.setText("⌫"); special = true; weight = 1.5f; break;
            case "SPACE":
                b.setText("space"); weight = 5f; break;
            case "ENTER":
                b.setText("⏎"); special = true; weight = 1.5f; break;
            case "?123": case "ABC":
                b.setText(key); special = true; weight = 1.5f; break;
            default:
                b.setText(shift != Shift.OFF ? key.toUpperCase() : key);
        }
        b.setBackgroundResource(special ? R.drawable.key_special_bg : R.drawable.key_bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, weight);
        lp.setMargins(dp(2), dp(3), dp(2), dp(3));
        b.setLayoutParams(lp);

        if (key.equals("DEL")) {
            b.setOnClickListener(v -> deleteBack());
            b.setOnLongClickListener(v -> { deleteWord(); return true; });
        } else {
            b.setOnClickListener(v -> onKey(key));
        }
        return b;
    }

    private void onKey(String key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        switch (key) {
            case "SHIFT": {
                long now = System.currentTimeMillis();
                if (shift == Shift.ONCE && now - lastShiftTap < 400) shift = Shift.LOCK;
                else shift = (shift == Shift.OFF) ? Shift.ONCE : Shift.OFF;
                lastShiftTap = now;
                renderKeys();
                return;
            }
            case "SPACE": ic.commitText(" ", 1); return;
            case "ENTER": sendEnter(ic); return;
            case "?123": symbols = true; renderKeys(); return;
            case "ABC": symbols = false; renderKeys(); return;
            default:
                ic.commitText(shift != Shift.OFF ? key.toUpperCase() : key, 1);
                if (shift == Shift.ONCE) { shift = Shift.OFF; renderKeys(); }
        }
    }

    private void sendEnter(InputConnection ic) {
        EditorInfo ei = getCurrentInputEditorInfo();
        int action = ei != null ? ei.imeOptions & EditorInfo.IME_MASK_ACTION : EditorInfo.IME_ACTION_NONE;
        boolean noEnterAction = ei != null && (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE
                && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action);
        } else {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        }
    }

    private void deleteBack() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
        } else {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
        }
    }

    private void deleteWord() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(64, 0);
        if (before == null || before.length() == 0) return;
        int i = before.length();
        while (i > 0 && Character.isWhitespace(before.charAt(i - 1))) i--;
        while (i > 0 && !Character.isWhitespace(before.charAt(i - 1))) i--;
        ic.deleteSurroundingText(before.length() - i, 0);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
