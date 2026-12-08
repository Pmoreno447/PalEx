package pmoreno.padelApp.exceptions;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * GlobalExceptionHandler
 *
 * El formato de las respuestas está en docs/errors.md. ResponseEntityExceptionHandler se lo da a los errores propios de Spring
 * (JSON mal escrito, un id que no es UUID, un método no admitido...), con los textos de messages.properties.
 * Lo que no se recoge aquí (errores inesperados, 401 y 403) lo responde ProblemErrorController
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException rException){
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, rException.getMessage());
    }

    @ExceptionHandler
    public ProblemDetail handleBadRequest(BadRequestException bException){
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, bException.getMessage());
    }

    @ExceptionHandler
    public  ProblemDetail handleConflic(ConflictException cException){
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, cException.getMessage());
        if(cException.getType() != null){
            problem.setType(cException.getType().getUri());
        }
        return problem;
    }

    // Validación de los DTO (@Valid). "errors" lleva cada campo que falla con el mensaje escrito en su anotación,
    // para que el frontend pueda marcarlo. Si un campo incumple varias reglas, basta con una.
    // Es un @Override y no un @ExceptionHandler porque la clase padre ya recoge esta excepción, y no puede haber dos
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException vException, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request){
        Map<String, String> errors = new LinkedHashMap<>();
        vException.getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Hay campos no válidos");
        problem.setType(ProblemType.INVALID_FIELDS.getUri());
        problem.setProperty("errors", errors);
        return handleExceptionInternal(vException, problem, headers, status, request);
    }

    // 502: el servidor está bien pero falló un servicio externo. No se expone el mensaje de la pasarela
    @ExceptionHandler
    public ProblemDetail handlePaymentGateway(PaymentGatewayException pException){
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, pException.getMessage());
    }

    @ExceptionHandler
    public ProblemDetail handleSignatureVerificationException(BadSignatureException sException){
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, sException.getMessage());
    }
}
