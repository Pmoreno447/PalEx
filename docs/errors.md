# Errores de la API

Guía para quien haga un cliente de la API, como el frontend. Los endpoints y sus datos están en `/swagger-ui.html`, con la aplicación arrancada en desarrollo.

## Formato

Todos los errores responden con `Content-Type: application/problem+json` y el formato del estándar [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html):

```json
{
  "type": "/problems/slot-taken",
  "title": "Conflict",
  "status": 409,
  "detail": "El turno seleccionado para la fecha 2026-12-09T10:30 no está disponible",
  "instance": "/bookings"
}
```

| Campo | Qué es | ¿Va siempre? |
| --- | --- | --- |
| `status` | Código HTTP | Sí |
| `title` | Nombre del código, en inglés | Sí |
| `detail` | Qué ha pasado, en español y listo para enseñárselo al usuario | Sí |
| `instance` | Ruta a la que se llamó | Sí |
| `type` | Qué error es exactamente, para compararlo en el código | Solo en los de [esta tabla](#tipos) |
| `errors` | Campos que fallan y por qué | Solo con `/problems/invalid-fields` |

## Tipos

Dos errores pueden tener el mismo código. Los que necesitan una respuesta distinta del frontend llevan `type`:

| `type` | Código | Qué ha pasado | Qué hacer |
| --- | --- | --- | --- |
| `/problems/invalid-fields` | 400 | Hay campos del formulario mal rellenados | Marcar los campos de `errors` |
| `/problems/slot-taken` | 409 | Otra persona ha reservado ese turno | Volver a pedir los turnos libres |
| `/problems/pending-limit` | 409 | El usuario tiene demasiadas reservas sin pagar | Pedirle que las pague o que espere a que venzan |

Son identificadores, no direcciones: no hay ninguna página en esas rutas.

### Campos no válidos

`errors` lleva un mensaje por cada campo que falla, con el mismo nombre que en la petición:

```json
{
  "type": "/problems/invalid-fields",
  "title": "Bad Request",
  "status": 400,
  "detail": "Hay campos no válidos",
  "instance": "/bookings",
  "errors": {
    "courtId": "Hay que indicar una pista.",
    "initTime": "La hora de inicio es obligatoria"
  }
}
```

## Códigos

Para los errores sin `type` basta con el código:

| Código | Qué significa | Qué hacer |
| --- | --- | --- |
| 400 | La petición no es válida: un dato con el formato equivocado o que incumple una regla | Enseñar `detail` |
| 401 | Falta el token, ha caducado o no es válido | Renovar el token o volver a iniciar sesión |
| 403 | El usuario no tiene permiso | Enseñar `detail`. Iniciar sesión otra vez no lo arregla |
| 404 | No existe, o no es de este usuario | Enseñar `detail` |
| 409 | La petición es correcta, pero choca con el estado actual: torneo lleno, plazo de cancelación terminado… | Enseñar `detail` y recargar los datos |
| 500 | Fallo del servidor | Enseñar `detail` y dejar que lo intente más tarde |
| 502 | Ha fallado la pasarela de pago | Enseñar `detail` y dejar que lo intente de nuevo |

Un 405 o un 415 indican un error en el cliente: el método o el formato de la petición no son los que espera la ruta.

## Reglas

- **`detail` se enseña, no se compara.** El texto puede cambiar en cualquier momento. Para decidir en el código están `status` y `type`.
- **Un `type` desconocido se trata como un error sin `type`.** Se pueden añadir tipos nuevos, pero los que hay no cambian de nombre.
- **Puede llegar una respuesta que no sea JSON**, por ejemplo si la URL está mal formada o si responde un proxy antes que la aplicación. En ese caso solo cuenta el código HTTP.

## Ejemplo

```js
async function callApi(url, options) {
  const response = await fetch(url, options);
  if (response.ok) return response;

  // Si el cuerpo no es JSON, nos quedamos con el código
  const problem = await response.json().catch(() => ({ status: response.status }));

  if (problem.status === 401) return login();
  if (problem.type === "/problems/invalid-fields") return markFields(problem.errors);
  if (problem.type === "/problems/slot-taken") reloadSlots();
  showMessage(problem.detail ?? "Algo ha fallado. Inténtalo más tarde");
}
```
