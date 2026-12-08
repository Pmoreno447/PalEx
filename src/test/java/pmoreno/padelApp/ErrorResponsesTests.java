package pmoreno.padelApp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import pmoreno.padelApp.exceptions.ProblemType;
import pmoreno.padelApp.service.CourtService;

// El contrato de docs/errors.md: todos los errores responden con el mismo formato.
// Con el servidor arrancado de verdad: los errores que no recoge GlobalExceptionHandler pasan por la ruta interna /error,
// y los tests de los controllers (@WebMvcTest) no hacen esa redirección
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles({"dev", "local"})
public class ErrorResponsesTests {

    @Autowired
    private RestTestClient restTestClient;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CourtService courtService;

    @BeforeEach
    void setUp(){
        // "Bearer tokenUser" -> usuario nuevo, que se da de alta como USER
        when(jwtDecoder.decode("tokenUser"))
            .thenReturn(Jwt.withTokenValue("tokenUser").header("alg", "none").subject("error-responses-user").build());
    }

    private RestTestClient.ResponseSpec postBookingAsUser(String json){
        return restTestClient.post()
            .uri("/bookings")
            .header("Authorization", "Bearer tokenUser")
            .contentType(MediaType.APPLICATION_JSON)
            .body(json)
            .exchange();
    }

    @Test
    @DisplayName("Should tell a user which fields are not valid and why")
    void shouldReturnInvalidFields_whenBodyIsNotValid(){
        postBookingAsUser("{}")
            .expectStatus().isBadRequest()
            .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
                .jsonPath("$.type").isEqualTo("/problems/invalid-fields")
                .jsonPath("$.errors.courtId").isEqualTo("Hay que indicar una pista.")
                .jsonPath("$.errors.initTime").isEqualTo("La hora de inicio es obligatoria");
    }

    @Test
    @DisplayName("Should return bad request, and not forbidden, when a user sends malformed JSON")
    void shouldReturnBadRequest_whenJsonIsMalformed(){
        postBookingAsUser("{\"courtId\":")
            .expectStatus().isBadRequest()
            .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("El cuerpo de la petición no es válido");
    }

    // toISOString() da la hora en UTC, acabada en Z. Si se aceptara, se guardaría como si fuera la hora del club
    @Test
    @DisplayName("Should reject a date with time zone instead of dropping it")
    void shouldReturnBadRequest_whenDateHasTimeZone(){
        postBookingAsUser("{\"courtId\": 1, \"initTime\": \"2020-01-01T08:00:00.000Z\"}")
            .expectStatus().isBadRequest()
            .expectBody()
                .jsonPath("$.detail").isEqualTo("El cuerpo de la petición no es válido");
    }

    @Test
    @DisplayName("Should explain an unauthorized error and keep the WWW-Authenticate header when there is no token")
    void shouldReturnProblem_whenUnauthorized(){
        restTestClient.get()
            .uri("/users/me")
            .exchange()
            .expectStatus().isUnauthorized()
            .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .expectHeader().exists("WWW-Authenticate")
            .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.detail").isEqualTo("Hay que iniciar sesión")
                .jsonPath("$.instance").isEqualTo("/users/me");
    }

    @Test
    @DisplayName("Should explain a forbidden error when a user calls an admin route")
    void shouldReturnProblem_whenForbidden(){
        restTestClient.post()
            .uri("/courts")
            .header("Authorization", "Bearer tokenUser")
            .contentType(MediaType.APPLICATION_JSON)
            .body("{}")
            .exchange()
            .expectStatus().isForbidden()
            .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
                .jsonPath("$.status").isEqualTo(403)
                .jsonPath("$.detail").isEqualTo("No tienes permiso para hacer esto");
    }

    @Test
    @DisplayName("Should not reveal the message of an unexpected error")
    void shouldHideDetails_whenErrorIsUnexpected(){
        when(courtService.getCourts(anyBoolean())).thenThrow(new IllegalStateException("password=secreta"));

        String body = restTestClient.get()
            .uri("/courts?message=true&trace=true")
            .exchange()
            .expectStatus().isEqualTo(500)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body)
            .contains("\"status\":500", "\"detail\":\"Ha ocurrido un error inesperado\"", "\"instance\":\"/courts\"")
            .doesNotContain("secreta").doesNotContain("IllegalStateException");
    }

    @Test
    @DisplayName("Should describe the error format in the API docs")
    void shouldDocumentProblem(){
        restTestClient.get()
            .uri("/v3/api-docs")
            .exchange()
            .expectStatus().isOk()
            .expectBody()
                .jsonPath("$.paths['/bookings'].post.responses.default.content['application/problem+json'].schema.$ref")
                    .isEqualTo("#/components/schemas/Problem")
                .jsonPath("$.components.schemas.Problem.properties.type.enum.length()").isEqualTo(ProblemType.values().length);
    }
}
