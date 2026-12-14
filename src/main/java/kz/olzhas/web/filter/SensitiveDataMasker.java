package kz.olzhas.web.filter;

import java.util.regex.Pattern;

public final class SensitiveDataMasker {
    private static final Pattern PASSWORD_FIELD = Pattern.compile(
            "(\"[A-Za-z]*password\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"?", Pattern.CASE_INSENSITIVE);
    private static final String MASK = "\"****\"";

    private SensitiveDataMasker() {
    }

    public static String mask(String json) {
        return json == null ? null : PASSWORD_FIELD.matcher(json).replaceAll("$1" + MASK);
    }
}
