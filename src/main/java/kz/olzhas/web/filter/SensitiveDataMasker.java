package kz.olzhas.web.filter;

import java.util.regex.Pattern;

public final class SensitiveDataMasker {
    private static final Pattern SECRET_FIELD = Pattern.compile(
            "(\"[A-Za-z]*(?:password|token)\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"?", Pattern.CASE_INSENSITIVE);
    private static final String MASK = "\"****\"";

    private SensitiveDataMasker() {
    }

    public static String mask(String json) {
        return json == null ? null : SECRET_FIELD.matcher(json).replaceAll("$1" + MASK);
    }
}
