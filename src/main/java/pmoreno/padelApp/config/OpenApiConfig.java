package pmoreno.padelApp.config;

import java.util.Arrays;
import java.util.List;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import pmoreno.padelApp.exceptions.ProblemType;

// Documentación de la API para quien haga el frontend: springdoc la genera a partir de los controllers y los DTO.
// Se ve en /swagger-ui.html. Solo en dev: en producción está apagada (application.properties)
@Configuration
@Profile ("dev")
public class OpenApiConfig {
    private static final String TOKEN = "token";
    private static final String PROBLEM = "Problem";

    // Se puede leer sin token. Solo se aplica a estas rutas: probar un endpoint desde la página sí pasa por SecurityConfig
    @Bean
    @Order (2)
    SecurityFilterChain openApiFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .build();
    }

    @Bean
    OpenAPI openApi(){
        return new OpenAPI()
            .info(new Info().title("PalEx").version("v1").description("""
                Los errores se explican en `docs/errors.md`.

                Las fechas van en la hora local del club y sin zona horaria: `2026-12-10T09:00:00`. \
                Las que acaban en `Z`, como las de `toISOString()`, se rechazan. Una fecha sin rellenar se manda como `null`, no como `""`."""))
            // Botón "Authorize" para pegar el token y probar los endpoints con sesión
            .addSecurityItem(new SecurityRequirement().addList(TOKEN))
            .components(new Components()
                .addSecuritySchemes(TOKEN, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    // Todos los errores tienen el mismo formato, así que se describe una vez y se añade a cada endpoint como "default",
    // que en OpenAPI significa "cualquier otro código". El esquema va aquí y no en openApi(): springdoc quita los que nadie usa
    // antes de llegar a este paso
    @Bean
    OpenApiCustomizer problemResponse(){
        Content content = new Content().addMediaType(MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            new io.swagger.v3.oas.models.media.MediaType().schema(new Schema<>().$ref(PROBLEM)));

        return openApi -> {
            openApi.getComponents().addSchemas(PROBLEM, problemSchema());
            openApi.getPaths().values().stream()
                .flatMap(path -> path.readOperations().stream())
                .forEach(operation -> operation.getResponses()
                    .addApiResponse("default", new ApiResponse().description("Error").content(content)));
        };
    }

    private Schema<?> problemSchema(){
        List<String> types = Arrays.stream(ProblemType.values())
            .map(type -> type.getUri().toString())
            .toList();

        return new ObjectSchema()
            .addProperty("type", new StringSchema()._enum(types)
                .description("Qué error es, para compararlo en el código. Solo lo llevan algunos"))
            .addProperty("title", new StringSchema().description("Nombre del código HTTP"))
            .addProperty("status", new IntegerSchema().description("Código HTTP"))
            .addProperty("detail", new StringSchema().description("Texto para enseñar al usuario. Puede cambiar: no hay que compararlo"))
            .addProperty("instance", new StringSchema().description("Ruta a la que se llamó"))
            .addProperty("errors", new ObjectSchema().additionalProperties(new StringSchema())
                .description("Campos que fallan y por qué. Solo con " + ProblemType.INVALID_FIELDS.getUri()))
            .required(List.of("title", "status", "detail", "instance"));
    }
}
