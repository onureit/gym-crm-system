package kz.olzhas.web.filter;

import java.util.regex.Pattern;

/** Hides password values in JSON before it is written to the logs. */
public final class SensitiveDataMasker {
    // Any "...password" field; the closing quote is optional, so a value cut off at the end is masked too.
    private static final Pattern PASSWORD_FIELD = Pattern.compile(
            "(\"[A-Za-z]*password\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"?", Pattern.CASE_INSENSITIVE);
    private static final String MASK = "\"****\"";

    private SensitiveDataMasker() {
    }

    public static String mask(String json) {
        return json == null ? null : PASSWORD_FIELD.matcher(json).replaceAll("$1" + MASK);
    }
}
