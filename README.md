# PalEx

Backend en Spring Boot para la gestión de clubes de pádel: reservas con pago, torneos, estadísticas entre amigos y acceso a las pistas mediante QR.

La idea nace de un problema real: en mi pueblo, reservar una pista pasa por llamar al alcalde, recoger la llave en una tienda, devolverla al terminar y pagar en el ayuntamiento al día siguiente. PalEx resuelve todo eso desde el móvil.

Sus cuatro módulos son **independientes**, así que cada club activa solo los que necesita. Un club que ya gestione sus llaves puede usar únicamente las reservas.

## Estado del proyecto

En desarrollo, actualmente existe soporte para:
- Gestión de usuarios mediante tokens JWT (Revisar EP-01 [aquí](./docs/roadmap.md))
- Gestión de pistas y comprobar su disponibilidad (Revisar EP-02 [aquí](./docs/roadmap.md))

## Stack

- **Java + Spring Boot**, como monolito modular.
- **PostgreSQL** como base de datos, con las tablas versionadas con Flyway. En desarrollo, H2 en memoria.
- **Autenticación y pagos delegados.** El proyecto no implementa un proveedor concreto: valida los tokens de un proveedor externo (Firebase, Auth0, Keycloak…) y define un puerto de pagos con una implementación simulada, de forma que cada despliegue enchufe Stripe, Redsys o lo que prefiera.

## Arrancar en local

Hace falta Java 21, Maven y una cuenta de Stripe en modo de prueba. No hay que instalar ninguna base de datos: se usa H2 en memoria, con datos de ejemplo que se recrean en cada arranque.

1. Crea `src/main/resources/application-local.properties` con tus claves de prueba. Git lo ignora:

   ```properties
   stripe.secret-key=sk_test_...
   stripe.secret-endpoint-key=whsec_...
   ```

2. Arranca con `mvn spring-boot:run`. Usa los perfiles `dev` y `local`.

Con la aplicación en marcha, la documentación de la API está en <http://localhost:8080/swagger-ui.html>: los endpoints, qué recibe y devuelve cada uno, y un botón para probarlos. Solo se publica en desarrollo.

Para recibir los pagos en local, deja en marcha `stripe listen --forward-to localhost:8080/handler/stripe`. El `whsec_` es el que muestra ese comando.

## Desplegar

La aplicación no tiene perfil por defecto: en el servidor hay que indicar `prod`, y sin perfil no arranca. Se configura con variables de entorno:

| Variable | Valor |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DB_URL` | `jdbc:postgresql://servidor:5432/base` |
| `DB_USERNAME`, `DB_PASSWORD` | Credenciales de PostgreSQL |
| `JWT_ISSUER_URI` | Dirección del proveedor que emite los tokens. Ver [la tabla de abajo](#proveedor-de-identidad) |
| `JWT_AUDIENCE` | Nombre de esta aplicación en ese proveedor. Los tokens emitidos para otra se rechazan |
| `STRIPE_SECRET_KEY` | Clave secreta de Stripe |
| `STRIPE_WEBHOOK_SECRET` | Secreto del webhook, creado en Stripe para `https://tu-dominio/handler/stripe` con los eventos `checkout.session.completed` y `checkout.session.expired` |
| `FRONTEND_URL` | Dirección del frontend, a la que se vuelve después de pagar |
| `TZ` | Zona horaria del club, por ejemplo `Europe/Madrid` |

Si falta alguna, la aplicación no arranca, salvo con `TZ`: sin ella usa la hora del servidor, que suele ser UTC, y dejaría reservar turnos ya empezados o cancelar fuera de plazo. Flyway crea y actualiza las tablas al arrancar, a partir de los ficheros de `src/main/resources/db/migration`.

### Proveedor de identidad

Sirve cualquiera que emita tokens JWT con OpenID Connect, sin tocar el código. Estos son los valores para los más habituales y lo que hay que preparar en su panel:

| | Firebase | Auth0 | Keycloak |
| --- | --- | --- | --- |
| `JWT_ISSUER_URI` | `https://securetoken.google.com/<id-del-proyecto>` | `https://<tu-dominio>/`, con la barra final | `https://<servidor>/realms/<realm>` |
| `JWT_AUDIENCE` | `<id-del-proyecto>` | El *Identifier* de la API | El *Client ID* de la API |
| En su panel | Nada | Crear una *API* con firma RS256 y el perfil de token por defecto | Crear un cliente para la API y, en el cliente del frontend, un mapper *Audience* que lo incluya |
| El frontend envía | El ID token | El access token, pedido con el parámetro `audience` | El access token |

Documentación de cada uno: [Firebase](https://firebase.google.com/docs/auth/admin/verify-id-tokens), [Auth0](https://auth0.com/docs/secure/tokens/access-tokens/get-access-tokens), [Keycloak](https://www.keycloak.org/docs/latest/server_admin/#audience-support).

### Primer administrador

Todos los usuarios se registran como `USER`, así que el primero se nombra a mano. Tiene que haber iniciado sesión al menos una vez, para que exista en la base de datos:

```sql
update users set role = 'ADMIN' where email = 'correo@ejemplo.com';
```

Algunos proveedores, como Auth0, no incluyen el correo en el token. En ese caso, búscalo por su identificador en el proveedor (el `sub` del token): `where provider_id = '...'`.

## Documentación

| Documento | Qué encontrarás |
| --- | --- |
| [Concepto](./docs/concept.md) | Qué hace la aplicación, de dónde surge la idea y por qué se ha elegido este stack. |
| [Arquitectura](./docs/architecture.md) | Modelo de datos, casos de uso, flujos principales y organización del código. |
| [Errores de la API](./docs/errors.md) | El formato de los errores y qué hacer con cada uno desde el frontend. |
| [Roadmap](./docs/roadmap.md) | Las épicas e historias de usuario previstas, con su orden de implementación. |
