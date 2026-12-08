package pmoreno.padelApp.config;

import org.springframework.boot.security.autoconfigure.web.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

// Acceso a la consola web de H2 sin token. Solo en dev: en producción la base de datos es PostgreSQL y la consola no existe,
// y una regla que la busque haría fallar las peticiones
@Configuration
@Profile ("dev")
public class H2ConsoleSecurityConfig {

    // Va antes que la de SecurityConfig, pero solo se aplica a las rutas de la consola
    @Bean
    @Order (1)
    SecurityFilterChain h2ConsoleFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher(PathRequest.toH2Console())
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin())) // la consola usa frames
            .build();
    }
}
