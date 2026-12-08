package pmoreno.padelApp.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import pmoreno.padelApp.config.SecurityConfig;
import pmoreno.padelApp.config.UserJwtConverter;
import pmoreno.padelApp.exceptions.ConflictException;
import pmoreno.padelApp.exceptions.ProblemType;
import pmoreno.padelApp.service.BookingService;

@Import (SecurityConfig.class)
@WebMvcTest({BookingController.class})
@AutoConfigureRestTestClient
public class BookingControllerTests {
    private static final UUID BOOKING_ID = UUID.randomUUID();

    @Autowired
    private RestTestClient restTestClient;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private UserJwtConverter userJwtConverter;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp(){
        // "Bearer tokenUser" -> usuario con ROLE_USER
        Jwt userJwt = Jwt.withTokenValue("tokenUser").header("alg", "none").subject("user-1").build();
        when(jwtDecoder.decode("tokenUser")).thenReturn(userJwt);
        when(userJwtConverter.convert(userJwt))
            .thenReturn(new JwtAuthenticationToken(userJwt, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    // ---------- POST /bookings ----------

    @Test
    @DisplayName("Should return conflict with its type, so the frontend can tell it apart, when the slot is taken")
    void shouldGetConflictType_whenSlotIsTaken(){
        when(bookingService.createNewBooking(any(), any()))
            .thenThrow(new ConflictException("El turno no está disponible", ProblemType.SLOT_TAKEN));

        restTestClient.post()
            .uri("/bookings")
            .header("Authorization", "Bearer tokenUser")
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"courtId\": 1, \"initTime\": \"2030-01-01T10:00:00\"}")
            .exchange()
            .expectStatus()
            .isEqualTo(409)
            .expectBody()
                .jsonPath("$.type").isEqualTo("/problems/slot-taken")
                .jsonPath("$.detail").isEqualTo("El turno no está disponible");
    }

    // ---------- POST /bookings/{id}/cancel ----------

    @Test
    @DisplayName("Should return no content when the booking is cancelled")
    void shouldGetNoContent_whenBookingIsCancelled(){
        restTestClient.post()
            .uri("/bookings/{id}/cancel", BOOKING_ID)
            .header("Authorization", "Bearer tokenUser")
            .exchange()
            .expectStatus()
            .isNoContent();

        // El usuario se toma del token (sub)
        verify(bookingService).bookingCancel("user-1", BOOKING_ID);
    }

    @Test
    @DisplayName("Should return unauthorized when there is no token")
    void shouldGetUnauthorized_whenNoToken(){
        restTestClient.post()
            .uri("/bookings/{id}/cancel", BOOKING_ID)
            .exchange()
            .expectStatus()
            .isUnauthorized();

        verify(bookingService, never()).bookingCancel(any(), any());
    }

    @Test
    @DisplayName("Should return conflict when the booking cannot be cancelled")
    void shouldGetConflict_whenBookingCannotBeCancelled(){
        doThrow(new ConflictException("El plazo para cancelar la reserva ha terminado"))
            .when(bookingService).bookingCancel("user-1", BOOKING_ID);

        restTestClient.post()
            .uri("/bookings/{id}/cancel", BOOKING_ID)
            .header("Authorization", "Bearer tokenUser")
            .exchange()
            .expectStatus()
            .isEqualTo(409);
    }
}
