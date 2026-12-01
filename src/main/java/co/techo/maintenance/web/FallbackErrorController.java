package co.techo.maintenance.web;

import jakarta.servlet.RequestDispatcher;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;

@RestController
public class FallbackErrorController implements ErrorController {

    private final ApiExceptionHandler problems;

    public FallbackErrorController(ApiExceptionHandler problems) {
        this.problems = problems;
    }

    @RequestMapping("/error")
    ResponseEntity<Object> error(WebRequest request) {
        Object failedWith =
                request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE, RequestAttributes.SCOPE_REQUEST);
        int status = failedWith instanceof Integer code ? code : HttpStatus.NOT_FOUND.value();
        return problems.forStatus(status, request);
    }
}
