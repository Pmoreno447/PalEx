package pmoreno.padelApp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;

@Configuration 
public class SecurityConfig {
    private final UserJwtConverter userJwtConverter;

    SecurityConfig(UserJwtConverter userJwtConverter) {
        this.userJwtConverter = userJwtConverter;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        BearerTokenAuthenticationEntryPoint unauthorized = new BearerTokenAuthenticationEntryPoint();
        BearerTokenAccessDeniedHandler forbidden = new BearerTokenAccessDeniedHandler();

        return http
            .authorizeHttpRequests(auth -> auth
                // Cuando algo falla, Spring redirige por dentro a /error para preparar la respuesta. Sin esta regla, esa redirección
                // pediría ser ADMIN y el usuario vería un 403 en vez de su 400 o su 500. No abre /error a llamadas desde fuera
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/courts").permitAll()
                .requestMatchers(HttpMethod.GET, "/courts/*/availability").permitAll()
                .requestMatchers(HttpMethod.GET, "/tournaments", "/tournaments/*").permitAll() // público: sin sesión se ven solo los abiertos
                .requestMatchers("/users/**").authenticated()
                .requestMatchers("/bookings/**").authenticated()
                .requestMatchers("/inscriptions/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/handler/stripe").permitAll() // lo llama Stripe, sin JWT: se autentica con la firma del evento
                .anyRequest().hasRole("ADMIN"))
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt((jwt) -> jwt.jwtAuthenticationConverter(userJwtConverter))
                // 401 y 403: Spring pone el código y la cabecera WWW-Authenticate, pero deja el cuerpo vacío.
                // sendError los manda a /error (ProblemErrorController) para que respondan con el formato de los demás errores
                .authenticationEntryPoint((request, response, exception) -> {
                    unauthorized.commence(request, response, exception);
                    response.sendError(response.getStatus());
                })
                .accessDeniedHandler((request, response, exception) -> {
                    forbidden.handle(request, response, exception);
                    response.sendError(response.getStatus());
                }))
            .csrf((csrf) -> csrf.disable())
            .build();
    } 
}
