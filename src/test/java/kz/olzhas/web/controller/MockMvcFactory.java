package kz.olzhas.web.controller;

import com.fasterxml.jackson.databind.SerializationFeature;

import kz.olzhas.web.error.EnglishMessageInterpolator;
import kz.olzhas.web.error.GlobalExceptionHandler;

import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** Standalone MockMvc with the same JSON, validation and error handling as the application. */
public final class MockMvcFactory {
    private MockMvcFactory() {
    }

    public static MockMvc standalone(Object... controllers) {
        LocalValidatorFactoryBean validator = EnglishMessageInterpolator.validator();
        validator.afterPropertiesSet();
        MappingJackson2HttpMessageConverter json = new MappingJackson2HttpMessageConverter(
                Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                        .build());

        return MockMvcBuilders.standaloneSetup(controllers)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(json)
                .build();
    }
}
