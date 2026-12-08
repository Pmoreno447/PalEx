package pmoreno.padelApp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration 
public class SecurityConfig {
    private final UserJwtConverter userJwtConverter;

    SecurityConfig(UserJwtConverter userJwtConverter) {
        this.userJwtConverter = userJwtConverter;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/courts").permitAll()
                .requestMatchers(HttpMethod.GET, "/courts/*/availability").permitAll()
                .requestMatchers(HttpMethod.GET, "/tournaments", "/tournaments/*").permitAll() // público: sin sesión se ven solo los abiertos
                .requestMatchers("/users/**").authenticated()
                .requestMatchers("/bookings/**").authenticated()
                .requestMatchers("/inscriptions/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/handler/stripe").permitAll() // lo llama Stripe, sin JWT: se autentica con la firma del evento
                .anyRequest().hasRole("ADMIN"))
            .oauth2ResourceServer(oauth2 -> oauth2.jwt((jwt) -> jwt.jwtAuthenticationConverter(userJwtConverter)))
            .csrf((csrf) -> csrf.disable())
            .build();
    } 
}
