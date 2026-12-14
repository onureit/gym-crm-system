package kz.olzhas.web.error;

import jakarta.validation.MessageInterpolator;

import org.hibernate.validator.messageinterpolation.ResourceBundleMessageInterpolator;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.Locale;

/** Validation messages in English whatever the server's locale, matching the other error messages. */
public class EnglishMessageInterpolator implements MessageInterpolator {
    private final MessageInterpolator delegate = new ResourceBundleMessageInterpolator();

    public static LocalValidatorFactoryBean validator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new EnglishMessageInterpolator());

        return validator;
    }

    @Override
    public String interpolate(String template, Context context) {
        return delegate.interpolate(template, context, Locale.ENGLISH);
    }

    @Override
    public String interpolate(String template, Context context, Locale locale) {
        return delegate.interpolate(template, context, Locale.ENGLISH);
    }
}
