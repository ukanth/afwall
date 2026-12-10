package dev.ukanth.ufirewall.util;

/**
 * The rules screen shows its dump in plain TextViews inside a scroll view. Those draw every line,
 * not only the visible ones, so a very large dump (many apps and rules) blocked the main thread
 * long enough for an ANR. Only part of it is shown; Copy, Export and Send report keep all of it.
 */
public final class DumpText {

    /** lines shown per section */
    public static final int MAX_LINES = 2000;

    private DumpText() {
    }

    public static final class Capped {
        public final String text;
        /** lines left out, 0 if none */
        public final int hidden;

        Capped(String text, int hidden) {
            this.text = text;
            this.hidden = hidden;
        }
    }

    /**
     * @param keepEnd keep the last {@code maxLines} lines (newest log entries) instead of the first
     */
    public static Capped cap(String text, int maxLines, boolean keepEnd) {
        if (text == null) {
            return new Capped("", 0);
        }
        int lines = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                lines++;
            }
        }
        if (lines <= maxLines) {
            return new Capped(text, 0);
        }
        int hidden = lines - maxLines;
        if (keepEnd) {
            // start after the hidden-th newline
            int pos = -1;
            for (int n = 0; n < hidden; n++) {
                pos = text.indexOf('\n', pos + 1);
            }
            return new Capped(text.substring(pos + 1), hidden);
        }
        // end before the maxLines-th newline
        int pos = -1;
        for (int n = 0; n < maxLines; n++) {
            pos = text.indexOf('\n', pos + 1);
        }
        return new Capped(text.substring(0, pos), hidden);
    }
}
