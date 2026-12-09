package android.text;

import java.util.Iterator;

/** Small text helpers. */
public class TextUtils {
    /** Where an ellipsis goes when text is too long. */
    public enum TruncateAt { START, MIDDLE, END, MARQUEE, END_SMALL }

    public static boolean isEmpty(CharSequence s) { return s == null || s.length() == 0; }

    public static boolean equals(CharSequence a, CharSequence b) {
        if (a == b) return true;
        if (a == null || b == null || a.length() != b.length()) return false;
        if (a instanceof String && b instanceof String) return a.equals(b);
        for (int i = 0; i < a.length(); i++) if (a.charAt(i) != b.charAt(i)) return false;
        return true;
    }

    public static String join(CharSequence delimiter, Object[] tokens) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) b.append(delimiter);
            b.append(String.valueOf(tokens[i]));
        }
        return b.toString();
    }

    public static String join(CharSequence delimiter, Iterable<?> tokens) {
        StringBuilder b = new StringBuilder();
        boolean first = true;
        for (Iterator<?> i = tokens.iterator(); i.hasNext(); ) {
            if (!first) b.append(delimiter);
            first = false;
            b.append(String.valueOf(i.next()));
        }
        return b.toString();
    }

    public static CharSequence concat(CharSequence... parts) {
        StringBuilder b = new StringBuilder();
        for (CharSequence p : parts) b.append(p);
        return b.toString();
    }

    public static int getTrimmedLength(CharSequence s) {
        int start = 0, end = s.length();
        while (start < end && s.charAt(start) <= ' ') start++;
        while (end > start && s.charAt(end - 1) <= ' ') end--;
        return end - start;
    }

    public static boolean isDigitsOnly(CharSequence s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return false;
        return true;
    }

    public static String htmlEncode(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '<') b.append("&lt;");
            else if (c == '>') b.append("&gt;");
            else if (c == '&') b.append("&amp;");
            else if (c == '"') b.append("&quot;");
            else if (c == '\'') b.append("&#39;");
            else b.append(c);
        }
        return b.toString();
    }

    public static int getLayoutDirectionFromLocale(java.util.Locale locale) { return 0; }   // left to right
}
