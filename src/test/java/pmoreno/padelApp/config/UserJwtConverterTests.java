package pmoreno.padelApp.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

import pmoreno.padelApp.repository.UserRepository;

// Con base de datos (H2) y no con mocks: lo que se prueba es que varias peticiones choquen de verdad al guardar
@SpringBootTest
@ActiveProfiles({"dev", "local"})
public class UserJwtConverterTests {
    private static final int REQUESTS = 5;

    @Autowired
    private UserJwtConverter userJwtConverter;

    @Autowired
    private UserRepository userRepository;

    private Jwt tokenOf(String providerId){
        return Jwt.withTokenValue("token").header("alg", "none")
            .subject(providerId)
            .claim("email", providerId + "@example.com")
            .build();
    }

    @Test
    @DisplayName("Should let every request in when a new user sends several at once, creating the user only once")
    void shouldRegisterOnce_whenFirstRequestsAreSimultaneous() throws Exception {
        String providerId = "new-user-" + UUID.randomUUID();
        Jwt jwt = tokenOf(providerId);

        // La barrera hace que los hilos salgan a la vez, como las peticiones de un navegador al entrar
        CyclicBarrier start = new CyclicBarrier(REQUESTS);
        List<Future<Authentication>> requests = new ArrayList<>();
        try (ExecutorService threads = Executors.newFixedThreadPool(REQUESTS)) {
            for (int i = 0; i < REQUESTS; i++) {
                requests.add(threads.submit(() -> {
                    start.await();
                    return userJwtConverter.convert(jwt);
                }));
            }
        }

        // get() lanza la excepción si alguna petición ha fallado
        for (Future<Authentication> request : requests) {
            Authentication authentication = request.get();
            assertEquals(providerId, authentication.getName());
            assertEquals("ROLE_USER", authentication.getAuthorities().iterator().next().getAuthority());
        }

        long rows = StreamSupport.stream(userRepository.findAll().spliterator(), false)
            .filter(user -> user.getProviderId().equals(providerId))
            .count();
        assertEquals(1, rows);
    }

    @Test
    @DisplayName("Should not hide the error when the user could not be created for another reason")
    void shouldRethrow_whenUserStillDoesNotExist(){
        // Por ejemplo, porque el correo ya lo tiene otro usuario
        UserRepository repository = mock(UserRepository.class);
        DataIntegrityViolationException error = new DataIntegrityViolationException("correo repetido");
        when(repository.findByProviderId("user-1")).thenReturn(Optional.empty());
        when(repository.save(any())).thenThrow(error);

        DataIntegrityViolationException thrown = assertThrows(DataIntegrityViolationException.class, () ->
            new UserJwtConverter(repository).convert(tokenOf("user-1"))
        );

        assertSame(error, thrown);
    }
}
