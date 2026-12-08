package pmoreno.padelApp.exceptions;

import java.net.URI;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

// Sustituye al controller que trae Spring para /error, la ruta interna a la que va lo que no recoge GlobalExceptionHandler:
// errores inesperados, fallos en los filtros de seguridad, 401 y 403. Así responden con el mismo formato que los demás.
// A propósito solo lee el código y la ruta, nunca la excepción: su mensaje podría enseñar datos internos. El error completo queda en el log
@RestController
public class ProblemErrorController implements ErrorController {

    @RequestMapping("${spring.web.error.path:/error}")
    public ProblemDetail error(HttpServletRequest request){
        HttpStatus status = status(request);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail(status));

        // Si no, Spring pondría /error en vez de la ruta a la que se llamó
        if(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String path){
            problem.setInstance(URI.create(path));
        }
        return problem;
    }

    // Sin código no viene de un error: alguien ha llamado a /error directamente
    private HttpStatus status(HttpServletRequest request){
        if(!(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code)){
            return HttpStatus.NOT_FOUND;
        }
        HttpStatus status = HttpStatus.resolve(code);
        return status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }

    private String detail(HttpStatus status){
        return switch (status) {
            case UNAUTHORIZED -> "Hay que iniciar sesión";
            case FORBIDDEN -> "No tienes permiso para hacer esto";
            case NOT_FOUND -> "Esta ruta no existe";
            default -> status.is4xxClientError() ? "La petición no es válida" : "Ha ocurrido un error inesperado";
        };
    }
}
