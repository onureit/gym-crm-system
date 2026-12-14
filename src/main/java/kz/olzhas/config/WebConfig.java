package kz.olzhas.config;

import kz.olzhas.web.error.EnglishMessageInterpolator;
import kz.olzhas.web.security.AuthenticationInterceptor;

import org.springframework.context.annotation.Configuration;
import org.springframework.validation.Validator;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Adds the authentication check to Spring Boot's MVC setup (no @EnableWebMvc, so Boot's defaults stay). */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AuthenticationInterceptor authenticationInterceptor;

    public WebConfig(AuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authenticationInterceptor).addPathPatterns("/api/**");
    }

    @Override
    public Validator getValidator() {
        return EnglishMessageInterpolator.validator();
    }
}
