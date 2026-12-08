package pmoreno.padelApp.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.util.Assert;

// En prod los tokens los valida Spring con lo que indica application-prod.properties: firma, caducidad, emisor y audiencia.
// Aquí solo se comprueba al arrancar que la audiencia tiene valor, porque Spring no avisa: si está vacía deja de
// comprobarla, y entraría cualquiera con un token que el mismo proveedor haya emitido para otra aplicación
@Configuration
@Profile ("prod")
public class ProdJwtConfig {

    ProdJwtConfig(@Value("${spring.security.oauth2.resourceserver.jwt.audiences}") String audience) {
        Assert.hasText(audience, "JWT_AUDIENCE está vacía: tiene que identificar a esta aplicación en el proveedor de tokens");
    }
}
