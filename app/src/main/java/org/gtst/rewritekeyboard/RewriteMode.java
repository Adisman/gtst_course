package org.gtst.rewritekeyboard;

/** The writing actions offered on the keyboard's AI toolbar. */
public enum RewriteMode {
    PARAPHRASE("Paraphrase",
            "Paraphrase the text: keep its meaning, but use different wording and sentence structure."),
    GRAMMAR("Fix grammar",
            "Correct spelling, grammar and punctuation. Change as little as possible otherwise."),
    FORMAL("Formal",
            "Rewrite the text in a clear, professional, formal tone."),
    FRIENDLY("Friendly",
            "Rewrite the text in a warm, friendly, conversational tone."),
    SHORTEN("Shorten",
            "Make the text more concise while keeping every key point."),
    EXPAND("Expand",
            "Expand the text with a little more detail and smoother flow, without inventing facts.");

    public final String label;
    public final String instruction;

    RewriteMode(String label, String instruction) {
        this.label = label;
        this.instruction = instruction;
    }
}
