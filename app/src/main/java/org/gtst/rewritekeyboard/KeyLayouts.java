package org.gtst.rewritekeyboard;

import java.util.HashMap;
import java.util.Map;

/** Letter layouts, symbol pages, and long-press alternatives. */
final class KeyLayouts {
    private KeyLayouts() {}

    static final String SHIFT = "SHIFT", DEL = "DEL", SPACE = "SPACE", ENTER = "ENTER",
            TO_SYMBOLS = "?123", TO_LETTERS = "ABC", TO_SYMBOLS2 = "=\\<", EMOJI = "EMOJI";

    static final class Layout {
        final String id, name;
        final String[] rows;   // three letter rows, one character per key
        Layout(String id, String name, String... rows) { this.id = id; this.name = name; this.rows = rows; }
    }

    static final Layout[] ALL = {
            new Layout("qwerty", "QWERTY (English)", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
            new Layout("azerty", "AZERTY (French)", "azertyuiop", "qsdfghjklm", "wxcvbn'"),
            new Layout("qwertz", "QWERTZ (German)", "qwertzuiop", "asdfghjkl", "yxcvbnm"),
            new Layout("dvorak", "Dvorak", "',.pyfgcrl", "aoeuidhtns", "qjkxbmwvz"),
            new Layout("colemak", "Colemak", "qwfpgjluy;", "arstdhneio", "zxcvbkm"),
    };

    static Layout byId(String id) {
        for (Layout l : ALL) if (l.id.equals(id)) return l;
        return ALL[0];
    }

    static final String NUMBER_ROW = "1234567890";

    static final String[][] SYMBOLS1 = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"@", "#", "$", "%", "&", "-", "+", "(", ")", "/"},
            {TO_SYMBOLS2, "*", "\"", "'", ":", ";", "!", "?", DEL},
    };
    static final String[][] SYMBOLS2 = {
            {"~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆"},
            {"£", "€", "¥", "₦", "^", "°", "=", "{", "}", "\\"},
            {TO_SYMBOLS, "©", "®", "™", "✓", "[", "]", "<", ">", DEL},
    };

    /** Characters offered when a key is long-pressed. */
    static final Map<String, String> ALTERNATES = new HashMap<>();
    static {
        ALTERNATES.put("a", "à á â ä æ ã å ā");
        ALTERNATES.put("c", "ç ć č");
        ALTERNATES.put("e", "è é ê ë ē ę ė");
        ALTERNATES.put("g", "ğ");
        ALTERNATES.put("i", "î ï í ī ì");
        ALTERNATES.put("l", "ł");
        ALTERNATES.put("n", "ñ ń");
        ALTERNATES.put("o", "ô ö ò ó œ ø ō õ");
        ALTERNATES.put("s", "ß ś š");
        ALTERNATES.put("u", "û ü ù ú ū");
        ALTERNATES.put("y", "ÿ ý");
        ALTERNATES.put("z", "ž ź ż");
        ALTERNATES.put(".", ", ? ! ' \" : ; - … @ #");
        ALTERNATES.put("$", "€ £ ¥ ₦ ₹ ¢");
        ALTERNATES.put("-", "_ – — ·");
        ALTERNATES.put("?", "¿");
        ALTERNATES.put("!", "¡");
        ALTERNATES.put("'", "‘ ’ ‚");
        ALTERNATES.put("\"", "“ ” „ « »");
    }
}
