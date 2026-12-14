package kz.olzhas.web.security;

import kz.olzhas.exceptions.AuthenticationException;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

public class BasicCredentialsTest {

    @Test
    public void parsesUsernameAndPassword() {
        BasicCredentials credentials = BasicCredentials.parse("Basic " + encode("John.Smith:pa:ss"));

        assertEquals("John.Smith", credentials.username());
        assertEquals("pa:ss", credentials.password());
    }

    @Test
    public void schemeIsCaseInsensitive() {
        assertEquals("John.Smith", BasicCredentials.parse("basic " + encode("John.Smith:x")).username());
    }

    @Test
    public void rejectsMissingOrMalformedHeaders() {
        assertThrows(AuthenticationException.class, () -> BasicCredentials.parse(null));
        assertThrows(AuthenticationException.class, () -> BasicCredentials.parse("Bearer abc"));
        assertThrows(AuthenticationException.class, () -> BasicCredentials.parse("Basic !!!"));
        assertThrows(AuthenticationException.class, () -> BasicCredentials.parse("Basic " + encode("nocolon")));
        assertThrows(AuthenticationException.class, () -> BasicCredentials.parse("Basic " + encode(":pass")));
    }

    @Test
    public void toStringHidesThePassword() {
        String text = BasicCredentials.parse("Basic " + encode("John.Smith:secret")).toString();

        assertFalse(text.contains("secret"));
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
