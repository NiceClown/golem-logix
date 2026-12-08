package com.golemlogix.system;

import javax.annotation.Nullable;

/**
 * Pure Java sanitization for inline Brass Nameplate custom names (Stamping Gateways &amp; Magnetic Cassettes):
 * strips ISO control characters and formatting section signs, trims whitespace, and caps length at {@link #MAX_LENGTH}.
 */
public final class NameSanitizer {
    public static final int MAX_LENGTH = 32;

    private NameSanitizer() {
    }

    public static String sanitize(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), MAX_LENGTH));
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c < 0x20 || c == 0x7F || c == '\u00A7') {
                continue;
            }
            sb.append(c);
        }
        String trimmed = sb.toString().trim();
        if (trimmed.length() > MAX_LENGTH) {
            trimmed = trimmed.substring(0, MAX_LENGTH).trim();
        }
        return trimmed;
    }
}
