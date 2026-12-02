package com.golemlogix.system;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-JVM tokenizer for inline Markdown guidebook links {@code [label](entry_or_url)}. */
public final class BookInlineLinks {
    public record Span(String text, String linkTarget) {
    }

    private static final Pattern INLINE_LINK = Pattern.compile("\\[([^\\]\\n]+)]\\(([A-Za-z0-9_.:/-]+)\\)");

    private BookInlineLinks() {
    }

    /** Splits {@code s} into plain text spans ({@code linkTarget == null}) and inline link spans. */
    public static List<Span> split(String s) {
        if (s == null || s.isEmpty()) {
            return List.of();
        }
        List<Span> out = new ArrayList<>();
        Matcher m = INLINE_LINK.matcher(s);
        int pos = 0;
        while (m.find()) {
            if (m.start() > pos) {
                out.add(new Span(s.substring(pos, m.start()), null));
            }
            out.add(new Span(m.group(1), m.group(2)));
            pos = m.end();
        }
        if (pos < s.length()) {
            out.add(new Span(s.substring(pos), null));
        }
        return out;
    }
}
