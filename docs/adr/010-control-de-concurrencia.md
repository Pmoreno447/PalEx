# ADR-010. Control de concurrencia en reservas y torneos

Las operaciones que compiten por un mismo hueco usan **bloqueo pesimista** (`@Lock`): las **reservas** bloquean la pista y las **inscripciones** bloquean el torneo.

## Motivo

Sin bloqueo, dos peticiones simultáneas pueden ver libre el mismo turno (HU-28) o la misma última plaza y salir adelante las dos. Con él, la segunda espera a que termine la primera y ya ve el hueco ocupado.

Para los torneos se valoró el bloqueo optimista (`@Version`), que no hace esperar a nadie pero obliga a gestionar los choques y a que el usuario reintente. El proyecto está pensado para clubes pequeños, donde la pérdida de rendimiento no se nota, así que se prefiere un único mecanismo que funcione siempre igual.

## Consecuencias

- Las reservas de una misma pista, y las inscripciones a un mismo torneo, se atienden de una en una. Las de pistas o torneos distintos no se afectan.
- El bloqueo dura toda la transacción, incluida la llamada a Stripe, así que la espera depende de lo que tarde en responder.
- Hay que bloquear **antes** de comprobar si hay hueco, y hacerlo en todas las operaciones que cambian las plazas de un torneo: inscribirse, cancelar, vencer y dar de baja el torneo. Si una se lo salta, el contador puede desajustarse.
