package org.gtst.rewritekeyboard;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keyboard with letters, two symbol pages, a full emoji panel, colour themes,
 * several layouts, and an AI toolbar that rewrites the selected text (or the whole field).
 */
public class KeyboardService extends InputMethodService {

    private enum Mode { LETTERS, SYMBOLS1, SYMBOLS2, EMOJI }
    private enum Shift { OFF, ONCE, LOCK }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    // Settings captured when the view was built.
    private KeyboardTheme theme;
    private KeyLayouts.Layout layout;
    private String builtSignature;
    private int keyHeight;
    private boolean numberRow;
    private boolean haptic;

    // Views.
    private LinearLayout keyRows;
    private LinearLayout emojiPanel;
    private HorizontalScrollView toolbar;
    private HorizontalScrollView altStrip;
    private LinearLayout altItems;
    private TextView status;
    private TextView undoButton;
    private TextView shiftKey;
    private final List<TextView> letterKeys = new ArrayList<>();

    // Emoji panel state.
    private LinearLayout emojiTabs;
    private GridView emojiGrid;
    private int emojiTab = -1;   // -1 = recent

    private Mode mode = Mode.LETTERS;
    private Shift shift = Shift.OFF;
    private long lastShiftTap;

    // Undo for the last AI rewrite.
    private String undoOriginal;
    private String undoReplacement;
    private boolean busy;

    // ------------------------------------------------------------- lifecycle

    @Override
    public View onCreateInputView() {
        theme = KeyboardTheme.byId(Prefs.theme(this));
        layout = KeyLayouts.byId(Prefs.layout(this));
        keyHeight = dp(Prefs.keyHeightDp(this));
        numberRow = Prefs.numberRow(this);
        haptic = Prefs.haptic(this);
        builtSignature = Prefs.appearanceSignature(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.background);
        root.setPadding(dp(3), dp(4), dp(3), dp(6));

        FrameLayout top = new FrameLayout(this);
        toolbar = buildToolbar();
        top.addView(toolbar);
        altStrip = buildAltStrip();
        top.addView(altStrip);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));

        status = new TextView(this);
        status.setTextColor(theme.hint);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setPadding(dp(8), 0, dp(8), dp(2));
        status.setVisibility(View.GONE);
        root.addView(status);

        FrameLayout content = new FrameLayout(this);
        keyRows = new LinearLayout(this);
        keyRows.setOrientation(LinearLayout.VERTICAL);
        content.addView(keyRows, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emojiPanel = buildEmojiPanel();
        emojiPanel.setVisibility(View.GONE);
        content.addView(emojiPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int rows = 4 + (numberRow ? 1 : 0);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, rows * keyHeight));

        showMode(mode == Mode.EMOJI ? Mode.LETTERS : mode);
        return root;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        if (!restarting) {
            undoOriginal = null;
            undoReplacement = null;
            shift = Shift.OFF;
        }
        int cls = attribute.inputType & InputType.TYPE_MASK_CLASS;
        mode = (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE)
                ? Mode.SYMBOLS1 : Mode.LETTERS;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!Prefs.appearanceSignature(this).equals(builtSignature)
                || haptic != Prefs.haptic(this)) {
            setInputView(onCreateInputView());   // settings changed since the view was built
        } else {
            showMode(mode);
        }
        hideAlternates();
        showStatus(null);
        updateUndo();
        autoShift();
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- toolbar

    private HorizontalScrollView buildToolbar() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        for (RewriteMode m : RewriteMode.values()) {
            TextView b = chip(m.label);
            b.setOnClickListener(v -> { tap(v); runRewrite(m); });
            bar.addView(b);
        }
        undoButton = chip("↶ Undo");
        undoButton.setOnClickListener(v -> { tap(v); undoRewrite(); });
        bar.addView(undoButton);
        scroll.addView(bar);
        return scroll;
    }

    private TextView chip(String label) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(theme.accentText);
        b.setGravity(Gravity.CENTER);
        b.setBackground(theme.accentBackground(density(), 17));
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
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

    // ------------------------------------------------- long-press alternates

    private HorizontalScrollView buildAltStrip() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setBackgroundColor(theme.background);
        altItems = new LinearLayout(this);
        altItems.setOrientation(LinearLayout.HORIZONTAL);
        altItems.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(altItems);
        scroll.setVisibility(View.GONE);
        return scroll;
    }

    /** Shows choices (accents, skin tones…) in the strip above the keys. */
    private void showAlternates(String[] options, boolean isEmoji) {
        altItems.removeAllViews();
        for (String o : options) {
            TextView t = new TextView(this);
            t.setText(o);
            t.setTextColor(theme.keyText);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, isEmoji ? 24 : 20);
            t.setGravity(Gravity.CENTER);
            t.setBackground(theme.keyBackground(density()));
            t.setClickable(true);
            t.setOnClickListener(v -> {
                tap(v);
                commit(o);
                if (isEmoji) Prefs.addRecentEmoji(this, o);
                hideAlternates();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(isEmoji ? 46 : 40), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            altItems.addView(t, lp);
        }
        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextColor(theme.hint);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        close.setGravity(Gravity.CENTER);
        close.setClickable(true);
        close.setOnClickListener(v -> hideAlternates());
        altItems.addView(close, new LinearLayout.LayoutParams(dp(40), dp(34)));
        altStrip.scrollTo(0, 0);
        altStrip.setVisibility(View.VISIBLE);
        toolbar.setVisibility(View.INVISIBLE);
    }

    private void hideAlternates() {
        if (altStrip == null) return;
        altStrip.setVisibility(View.GONE);
        toolbar.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------- key pages

    private void showMode(Mode m) {
        mode = m;
        if (keyRows == null) return;
        if (m == Mode.EMOJI) {
            keyRows.setVisibility(View.GONE);
            emojiPanel.setVisibility(View.VISIBLE);
            openEmojiPanel();
            return;
        }
        emojiPanel.setVisibility(View.GONE);
        keyRows.setVisibility(View.VISIBLE);
        renderKeys();
    }

    private void renderKeys() {
        keyRows.removeAllViews();
        letterKeys.clear();
        shiftKey = null;
        if (mode == Mode.LETTERS) {
            if (numberRow) addRow(split(KeyLayouts.NUMBER_ROW), 10, false);
            addRow(split(layout.rows[0]), 10, true);
            addRow(split(layout.rows[1]), 10, true);
            List<String> third = new ArrayList<>();
            third.add(KeyLayouts.SHIFT);
            third.addAll(split(layout.rows[2]));
            third.add(KeyLayouts.DEL);
            addRow(third, 0, true);
            addRow(bottomRow(KeyLayouts.TO_SYMBOLS), 0, false);
        } else {
            String[][] page = mode == Mode.SYMBOLS1 ? KeyLayouts.SYMBOLS1 : KeyLayouts.SYMBOLS2;
            for (String[] row : page) addRow(java.util.Arrays.asList(row), 0, false);
            addRow(bottomRow(KeyLayouts.TO_LETTERS), 0, false);
        }
        applyShiftLabels();
    }

    private static List<String> bottomRow(String switchKey) {
        List<String> row = new ArrayList<>();
        row.add(switchKey);
        row.add(KeyLayouts.EMOJI);
        row.add(",");
        row.add(KeyLayouts.SPACE);
        row.add(".");
        row.add(KeyLayouts.ENTER);
        return row;
    }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        s.codePoints().forEach(cp -> out.add(new String(Character.toChars(cp))));
        return out;
    }

    /** Adds a row; when {@code fullWidth} is set, shorter rows are centred with half-key gaps. */
    private void addRow(List<String> keys, int fullWidth, boolean letters) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        float gap = fullWidth > keys.size() ? (fullWidth - keys.size()) / 2f : 0f;
        if (gap > 0) r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, gap));
        for (String k : keys) r.addView(makeKey(k, letters));
        if (gap > 0) r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, gap));
        keyRows.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView makeKey(String key, boolean letterRow) {
        TextView b = new TextView(this);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(theme.keyText);
        b.setClickable(true);
        b.setLongClickable(true);
        float weight = 1f;
        boolean special = true;
        switch (key) {
            case KeyLayouts.SHIFT: shiftKey = b; weight = 1.5f; break;
            case KeyLayouts.DEL: b.setText("⌫"); weight = 1.5f; break;
            case KeyLayouts.SPACE:
                b.setText(layout.name.split(" ")[0]); b.setTextColor(theme.hint);
                weight = 4f; special = false; break;
            case KeyLayouts.ENTER: b.setText("⏎"); weight = 1.6f; break;
            case KeyLayouts.EMOJI: b.setText("☺"); weight = 1.1f; break;
            case KeyLayouts.TO_SYMBOLS: case KeyLayouts.TO_LETTERS: case KeyLayouts.TO_SYMBOLS2:
                b.setText(key); weight = 1.4f; break;
            default:
                b.setText(key);
                special = false;
                if (letterRow && Character.isLetter(key.codePointAt(0))) letterKeys.add(b);
        }
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, b.getText().length() == 1 ? 21 : 14);
        if (key.equals(KeyLayouts.ENTER)) {
            b.setBackground(theme.accentBackground(density(), 6));
            b.setTextColor(theme.accentText);
        } else {
            b.setBackground(special ? theme.specialKeyBackground(density()) : theme.keyBackground(density()));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, weight);
        lp.setMargins(dp(2), dp(3), dp(2), dp(3));
        b.setLayoutParams(lp);

        b.setOnClickListener(v -> { tap(v); onKey(key); });
        b.setOnLongClickListener(v -> onLongKey(key));
        return b;
    }

    private void applyShiftLabels() {
        boolean upper = shift != Shift.OFF;
        for (TextView t : letterKeys) {
            String s = t.getText().toString();
            t.setText(upper ? s.toUpperCase() : s.toLowerCase());
        }
        if (shiftKey != null) {
            shiftKey.setText(shift == Shift.LOCK ? "⇪" : "⇧");
            shiftKey.setTextColor(shift == Shift.OFF ? theme.keyText : theme.accent);
            if (theme.accent == theme.keySpecial) shiftKey.setTextColor(theme.keyText);
        }
    }

    private void setShift(Shift s) {
        if (shift == s) return;
        shift = s;
        applyShiftLabels();
    }

    /** Capitalise automatically at the start of a sentence, where the app asks for it. */
    private void autoShift() {
        if (shift == Shift.LOCK || mode != Mode.LETTERS) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ic == null || ei == null) return;
        setShift(ic.getCursorCapsMode(ei.inputType) != 0 ? Shift.ONCE : Shift.OFF);
    }

    // ------------------------------------------------------------- key input

    private void onKey(String key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        hideAlternates();
        switch (key) {
            case KeyLayouts.SHIFT: {
                long now = System.currentTimeMillis();
                if (shift == Shift.ONCE && now - lastShiftTap < 400) setShift(Shift.LOCK);
                else setShift(shift == Shift.OFF ? Shift.ONCE : Shift.OFF);
                lastShiftTap = now;
                return;
            }
            case KeyLayouts.DEL: deleteBack(); autoShift(); return;
            case KeyLayouts.SPACE: commit(" "); return;
            case KeyLayouts.ENTER: sendEnter(ic); autoShift(); return;
            case KeyLayouts.TO_SYMBOLS: showMode(Mode.SYMBOLS1); return;
            case KeyLayouts.TO_SYMBOLS2: showMode(Mode.SYMBOLS2); return;
            case KeyLayouts.TO_LETTERS: showMode(Mode.LETTERS); autoShift(); return;
            case KeyLayouts.EMOJI: showMode(Mode.EMOJI); return;
            default: commit(shift != Shift.OFF ? key.toUpperCase() : key);
        }
    }

    private boolean onLongKey(String key) {
        switch (key) {
            case KeyLayouts.DEL: deleteWord(); autoShift(); return true;
            case KeyLayouts.SPACE: {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.showInputMethodPicker();
                return true;
            }
            case KeyLayouts.EMOJI: case KeyLayouts.ENTER: return false;
        }
        String alts = KeyLayouts.ALTERNATES.get(key);
        if (alts == null) return false;
        String[] options = alts.split(" ");
        if (shift != Shift.OFF) {
            for (int i = 0; i < options.length; i++) options[i] = options[i].toUpperCase();
        }
        showAlternates(options, false);
        return true;
    }

    private void commit(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.commitText(text, 1);
        if (mode == Mode.LETTERS) {
            if (shift == Shift.ONCE) setShift(Shift.OFF);
            if (text.equals(" ")) autoShift();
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

    // ------------------------------------------------------------ emoji panel

    private LinearLayout buildEmojiPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        emojiTabs = new LinearLayout(this);
        emojiTabs.setOrientation(LinearLayout.HORIZONTAL);
        tabScroll.addView(emojiTabs);
        panel.addView(tabScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

        emojiGrid = new GridView(this);
        emojiGrid.setNumColumns(GridView.AUTO_FIT);
        emojiGrid.setColumnWidth(dp(44));
        emojiGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        emojiGrid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        emojiGrid.setVerticalScrollBarEnabled(false);
        panel.addView(emojiGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.addView(makeKey(KeyLayouts.TO_LETTERS, false));
        bottom.addView(makeKey(KeyLayouts.SPACE, false));
        bottom.addView(makeKey(KeyLayouts.DEL, false));
        panel.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(keyHeight * 0.9f)));
        return panel;
    }

    private void openEmojiPanel() {
        List<EmojiData.Category> cats = EmojiData.load(this);
        emojiTabs.removeAllViews();
        addEmojiTab("🕘", -1);
        for (int i = 0; i < cats.size(); i++) addEmojiTab(cats.get(i).icon, i);
        if (emojiTab == -1 && Prefs.recentEmoji(this).isEmpty()) emojiTab = 0;
        selectEmojiTab(emojiTab);
    }

    private void addEmojiTab(String icon, int index) {
        TextView t = new TextView(this);
        t.setText(icon);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setTag(index);
        t.setOnClickListener(v -> { tap(v); selectEmojiTab(index); });
        emojiTabs.addView(t, new LinearLayout.LayoutParams(dp(46), dp(38)));
    }

    private void selectEmojiTab(int index) {
        emojiTab = index;
        for (int i = 0; i < emojiTabs.getChildCount(); i++) {
            View tab = emojiTabs.getChildAt(i);
            boolean selected = ((Integer) tab.getTag()) == index;
            tab.setBackground(selected ? theme.accentBackground(density(), 19) : null);
        }
        List<EmojiData.Emoji> items = new ArrayList<>();
        if (index == -1) {
            for (String e : Prefs.recentEmoji(this)) items.add(new EmojiData.Emoji(e, new String[0]));
        } else {
            List<EmojiData.Category> cats = EmojiData.load(this);
            if (index < cats.size()) items.addAll(cats.get(index).emoji);
        }
        emojiGrid.setAdapter(new EmojiAdapter(items));
        emojiGrid.setSelection(0);
    }

    private final class EmojiAdapter extends BaseAdapter {
        private final List<EmojiData.Emoji> items;
        EmojiAdapter(List<EmojiData.Emoji> items) { this.items = items; }

        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView t = convertView instanceof TextView ? (TextView) convertView : new TextView(KeyboardService.this);
            if (convertView == null) {
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
                t.setGravity(Gravity.CENTER);
                t.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
                t.setBackground(theme.pressedOnlyBackground(density()));
            }
            EmojiData.Emoji e = items.get(position);
            t.setText(e.text);
            t.setOnClickListener(v -> {
                tap(v);
                commit(e.text);
                Prefs.addRecentEmoji(KeyboardService.this, e.text);
            });
            t.setOnLongClickListener(v -> {
                if (e.skinTones.length == 0) return false;
                String[] all = new String[e.skinTones.length + 1];
                all[0] = e.text;
                System.arraycopy(e.skinTones, 0, all, 1, e.skinTones.length);
                showAlternates(all, true);
                return true;
            });
            return t;
        }
    }

    // ------------------------------------------------------------- AI actions

    private void runRewrite(RewriteMode m) {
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
        showStatus(m.label + "…");
        final String model = Prefs.model(this);
        executor.execute(() -> {
            String result = null;
            String error = null;
            try {
                result = new AiWriter(key, model).rewrite(source, m);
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
        if (!selectionOnly) selectAll(ic);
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

    // ---------------------------------------------------------------- helpers

    private void tap(View v) {
        if (haptic) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private int dp(int v) {
        return Math.round(v * density());
    }
}
