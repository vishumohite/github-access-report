package com.github.accessreport.controller;

import com.github.accessreport.exception.GitHubApiException;
import com.github.accessreport.model.Models.*;
import com.github.accessreport.service.GitHubAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;

@RestController
@RequestMapping("/api")
public class AccessReportController {

    private final GitHubAccessService service;

    public AccessReportController(GitHubAccessService service) {
        this.service = service;
    }

    @GetMapping("/orgs/{org}/access-report")
    public Mono<AccessReport> getAccessReport(@PathVariable String org) {
        return service.generateReport(org);
    }

    @ExceptionHandler(GitHubApiException.class)
    public ResponseEntity<ErrorResponse> handleGitHubError(GitHubApiException ex) {
        int code = ex.getStatusCode();
        HttpStatus status = HttpStatus.valueOf(code >= 500 ? 502 : code);
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), status.getReasonPhrase(),
                        ex.getMessage(), Instant.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(500, "Internal Server Error",
                        ex.getMessage(), Instant.now()));
    }
}
