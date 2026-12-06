package io.github.pixelsuite;

final class ChangelogText {
    private ChangelogText() { }
    static String[] split(String line) {
        String s = line.trim();
        if (s.startsWith("\u2022")) return new String[]{"\u2022", s.substring(1).trim()};
        int space = s.indexOf(' ');
        if (space > 0 && space <= 8) {
            int first = s.codePointAt(0);
            if (!Character.isLetterOrDigit(first) && first > 0x2000) return new String[]{s.substring(0, space), s.substring(space + 1).trim()};
        }
        return new String[]{"\u2022", s};
    }

    static CharSequence item(String source) {
        int colon = source.indexOf(": ");
        if (colon < 0) colon = source.indexOf("\uff1a");
        if (colon <= 0 || colon > 48 || source.indexOf("**") >= 0 || source.substring(0, colon).indexOf(". ") >= 0) return format(source);
        android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
        text.append(source.substring(0, colon + 1));
        text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, colon + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append(format(source.substring(colon + 1)));
        return text;
    }

    private static final java.util.regex.Pattern LINK = java.util.regex.Pattern.compile("\\[([^\\]]+)\\]\\((https?://[^)\\s]+)\\)");
    static final class Link extends android.text.style.URLSpan {
        Link(String url) { super(url); }
        @Override public void updateDrawState(android.text.TextPaint ds) { super.updateDrawState(ds); ds.setUnderlineText(true); ds.setFakeBoldText(true); }
        @Override public void onClick(android.view.View widget) {
            try { widget.getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(getURL())).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Throwable t) { Health.caught(t); }
        }
    }
    private static CharSequence links(android.text.SpannableStringBuilder text) {
        java.util.regex.Matcher m = LINK.matcher(text.toString());
        java.util.ArrayList<int[]> at = new java.util.ArrayList<int[]>(); java.util.ArrayList<String[]> what = new java.util.ArrayList<String[]>();
        while (m.find()) { at.add(new int[]{m.start(), m.end()}); what.add(new String[]{m.group(1), m.group(2)}); }
        for (int i = at.size() - 1; i >= 0; i--) {
            int start = at.get(i)[0], end = at.get(i)[1]; String label = what.get(i)[0], url = what.get(i)[1];
            text.replace(start, end, label);
            text.setSpan(new Link(url), start, start + label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    static void tappable(android.widget.TextView v) {
        CharSequence t = v.getText();
        if (t instanceof android.text.Spanned && ((android.text.Spanned) t).getSpans(0, t.length(), Link.class).length > 0) v.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
    }

    static CharSequence format(String source) {
        android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder();
        int at = 0;
        while (at < source.length()) {
            int open = source.indexOf("**", at);
            if (open < 0) { text.append(source.substring(at)); break; }
            boolean note = source.startsWith("***", open);
            String mark = note ? "***" : "**";
            int close = source.indexOf(mark, open + mark.length());
            if (close < 0) { text.append(source.substring(at)); break; }
            text.append(source.substring(at, open));
            int start = text.length();
            text.append(source.substring(open + mark.length(), close));
            if (text.length() > start) {
                text.setSpan(new android.text.style.StyleSpan(note ? android.graphics.Typeface.BOLD_ITALIC : android.graphics.Typeface.BOLD), start, text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (note) text.setSpan(new android.text.style.TypefaceSpan("serif"), start, text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            at = close + mark.length();
        }
        return links(text);
    }
}
