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

import pmoreno.padelApp.service.CourtService;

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
            .expectBody()
                .jsonPath("$.errors.courtId").isEqualTo("Hay que indicar una pista.")
                .jsonPath("$.errors.initTime").isEqualTo("La hora de inicio es obligatoria");
    }

    @Test
    @DisplayName("Should return bad request, and not forbidden, when a user sends malformed JSON")
    void shouldReturnBadRequest_whenJsonIsMalformed(){
        postBookingAsUser("{\"courtId\":")
            .expectStatus().isBadRequest();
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

        assertThat(body).contains("500").doesNotContain("secreta").doesNotContain("IllegalStateException");
    }
}
