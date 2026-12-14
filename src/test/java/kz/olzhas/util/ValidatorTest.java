package kz.olzhas.util;

import kz.olzhas.exceptions.ValidationException;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class ValidatorTest {
    private static final LocalDate TODAY = LocalDate.now();

    @Test
    public void requireTextTrimsAndRejectsBlank() {
        assertEquals("John", Validator.requireText(" John ", "First name"));
        ValidationException e = assertThrows(ValidationException.class,
                () -> Validator.requireText(" ", "First name"));
        assertEquals("First name is required.", e.getMessage());
    }

    @Test
    public void requirePositiveRejectsZeroAndNull() {
        assertEquals(5, Validator.requirePositive(5, "Duration"));
        assertThrows(ValidationException.class, () -> Validator.requirePositive(0, "Duration"));
        assertThrows(ValidationException.class, () -> Validator.requirePositive(null, "Duration"));
    }

    @Test
    public void requireNotInFutureAllowsTodayAndNull() {
        assertEquals(TODAY, Validator.requireNotInFuture(TODAY, "Date of birth"));
        assertNull(Validator.requireNotInFuture(null, "Date of birth"));
        assertThrows(ValidationException.class,
                () -> Validator.requireNotInFuture(TODAY.plusDays(1), "Date of birth"));
    }

    @Test
    public void requireValidPeriodRejectsOnlyAnInvertedPeriod() {
        Validator.requireValidPeriod(TODAY, TODAY);
        Validator.requireValidPeriod(null, TODAY);
        Validator.requireValidPeriod(TODAY, null);
        assertThrows(ValidationException.class,
                () -> Validator.requireValidPeriod(TODAY, TODAY.minusDays(1)));
    }
}
