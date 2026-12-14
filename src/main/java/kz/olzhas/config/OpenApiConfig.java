package kz.olzhas.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

import kz.olzhas.web.security.PublicEndpoint;

import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocUIConfiguration;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.List;

/**
 * Swagger: the OpenAPI document is served at /v3/api-docs and the UI at /swagger-ui/index.html.
 * The application does not use Spring Boot, so springdoc's configuration is imported explicitly.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Gym CRM API", version = "v1",
                description = "Trainee and trainer profiles, trainer assignments and trainings. "
                        + "Every endpoint except registration and password change needs HTTP Basic credentials."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
// Order matters: several of these are conditional on the ones listed before them.
@Import({
        SpringDocConfiguration.class,
        SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class,
        SwaggerConfig.class,
        SwaggerUiConfigProperties.class,
        SwaggerUiOAuthProperties.class,
        SpringDocUIConfiguration.class
})
public class OpenApiConfig {
    public static final String BASIC_AUTH = "basicAuth";

    /** Documents {@link PublicEndpoint} handlers as open, from the same annotation the interceptor reads. */
    @Bean
    public OperationCustomizer publicEndpointCustomizer() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.hasMethodAnnotation(PublicEndpoint.class)) {
                operation.setSecurity(List.of());
            }

            return operation;
        };
    }
}
