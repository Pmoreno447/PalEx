package pmoreno.padelApp.exceptions;

import java.net.URI;

// Campo "type" de los errores: lo que compara el frontend para saber qué ha pasado, porque el texto de "detail" puede cambiar.
// Solo hace falta en los errores ante los que el frontend actúa distinto. Forman parte del contrato (docs/errors.md):
// se pueden añadir, pero no renombrar. La ruta es solo un nombre, no hay ninguna página detrás
public enum ProblemType {
    INVALID_FIELDS("/problems/invalid-fields"),
    SLOT_TAKEN("/problems/slot-taken"),
    PENDING_LIMIT("/problems/pending-limit");

    private final URI uri;

    ProblemType(String uri){
        this.uri = URI.create(uri);
    }

    public URI getUri(){
        return uri;
    }
}
