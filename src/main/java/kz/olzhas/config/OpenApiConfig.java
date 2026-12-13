package kz.olzhas.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

import kz.olzhas.web.security.PublicEndpoint;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** Swagger: the OpenAPI document is served at /v3/api-docs and the UI at /swagger-ui/index.html. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Gym CRM API", version = "v1",
                description = "Trainee and trainer profiles, trainer assignments and trainings. "
                        + "Every endpoint except registration and password change needs HTTP Basic credentials."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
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
