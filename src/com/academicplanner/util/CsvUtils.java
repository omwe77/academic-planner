package com.academicplanner.util;

import java.util.ArrayList;
import java.util.List;

/**
 * RFC 4180 style CSV quoting helpers.
 *
 * <p>Fields containing a comma or quote are wrapped in double quotes and embedded
 * quotes are doubled. Newlines are additionally escaped as {@code \n} so that one
 * record always occupies exactly one physical line, which keeps line-by-line
 * reading safe. Keeping this in one place means every record type is written and
 * read with the same rules.</p>
 */
public final class CsvUtils {

    private CsvUtils() {
        // utility class
    }

    /** Escapes one field for storage. */
    public static String escape(String value) {
        String text = value == null ? "" : value;
        // Backslash first, so the escapes added below are not doubled again.
        text = text.replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace("\r", "\\r");

        boolean needsQuotes = text.indexOf(',') >= 0 || text.indexOf('"') >= 0;
        if (!needsQuotes) {
            return text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    /** Reverses {@link #escape(String)} for one already unquoted field. */
    private static String unescape(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == 'n') {
                    sb.append('\n');
                    i++;
                    continue;
                }
                if (next == 'r') {
                    sb.append('\r');
                    i++;
                    continue;
                }
                if (next == '\\') {
                    sb.append('\\');
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** Joins fields into one CSV line. */
    public static String join(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(fields[i]));
        }
        return sb.toString();
    }

    /**
     * Splits one CSV line into fields, honouring quoted sections.
     *
     * @param line a single record line
     * @return the unquoted fields
     */
    public static List<String> split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(unescape(current.toString()));
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(unescape(current.toString()));
        return fields;
    }
}
