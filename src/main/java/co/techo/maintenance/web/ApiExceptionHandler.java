package co.techo.maintenance.web;

import co.techo.commons.error.ConflictException;
import co.techo.commons.error.DomainException;
import co.techo.commons.error.ProblemDetails;
import co.techo.commons.error.ValidationException;
import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.shared.UpstreamException;
import jakarta.servlet.RequestDispatcher;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String INTERNAL_CODE = "INTERNAL_ERROR";

    @ExceptionHandler(DomainException.class)
    ResponseEntity<Object> domain(DomainException failure, WebRequest request) {
        return respond(failure.toProblemDetails(instance(request), requestId(request)));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> concurrentChange(WebRequest request) {
        return domain(
                new ConflictException("La solicitud cambió mientras la procesábamos. Vuelve a consultarla."),
                request);
    }

    @ExceptionHandler(UpstreamException.class)
    ResponseEntity<Object> upstream(UpstreamException failure, WebRequest request) {
        LOG.warn("Falló una dependencia", failure);
        return respond(problem(failure.status(), UpstreamException.CODE, failure.getMessage(), request));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception failure, WebRequest request) {
        LOG.error("Error inesperado", failure);
        return respond(problem(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                INTERNAL_CODE,
                "Ocurrió un error inesperado.",
                request));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception failure, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return forStatus(status.value(), request);
    }

    ResponseEntity<Object> forStatus(int status, WebRequest request) {
        ProblemDetails problem = switch (status) {
            case 400 -> new ValidationException(List.of()).toProblemDetails(instance(request), requestId(request));
            case 404 -> problem(404, "NOT_FOUND", "El recurso no existe.", request);
            case 405 -> problem(405, "METHOD_NOT_ALLOWED", "El método no está permitido aquí.", request);
            case 406 -> problem(406, "NOT_ACCEPTABLE", "No podemos responder en ese formato.", request);
            case 415 -> problem(415, "UNSUPPORTED_MEDIA_TYPE", "Envía el cuerpo en application/json.", request);
            default -> problem(500, INTERNAL_CODE, "Ocurrió un error inesperado.", request);
        };
        return respond(problem);
    }

    private static ProblemDetails problem(int status, String code, String detail, WebRequest request) {
        return new ProblemDetails(
                ProblemDetails.BLANK_TYPE,
                title(status),
                status,
                detail,
                instance(request),
                code,
                requestId(request),
                List.of());
    }

    private static String title(int status) {
        return switch (status) {
            case 404 -> "No encontrado";
            case 405 -> "Método no permitido";
            case 406 -> "No aceptable";
            case 415 -> "Tipo de contenido no admitido";
            case 502 -> "Puerta de enlace incorrecta";
            case 503 -> "Servicio no disponible";
            default -> "Error interno del servidor";
        };
    }

    private static ResponseEntity<Object> respond(ProblemDetails problem) {
        return ResponseEntity.status(problem.status())
                .contentType(MediaType.parseMediaType(ProblemDetails.MEDIA_TYPE))
                .body(problem.toMap());
    }

    private static URI instance(WebRequest request) {
        Object failedPath =
                request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI, RequestAttributes.SCOPE_REQUEST);
        return URI.create(failedPath instanceof String path
                ? path
                : ((ServletWebRequest) request).getRequest().getRequestURI());
    }

    private static String requestId(WebRequest request) {
        Object correlated =
                request.getAttribute(CorrelationFilter.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        return correlated instanceof RequestContext context
                ? context.requestId()
                : RequestContext.from(request::getHeader).requestId();
    }
}
