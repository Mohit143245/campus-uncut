package com.unilens.backend.controller;

import com.unilens.backend.model.Student;
import com.unilens.backend.service.AuthService;
import org.neo4j.driver.exceptions.AuthenticationException;
import org.neo4j.driver.exceptions.Neo4jException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final String googleClientId;

    public AuthController(
            AuthService authService,
            @Value("${google.oauth.client-id:}") String googleClientId) {
        this.authService = authService;
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of(
                "googleEnabled", !googleClientId.isEmpty(),
                "googleClientId", googleClientId,
                "passwordResetEmailEnabled", false,
                "demoResetCodeEnabled", authService.isDemoResetCodeEnabled()
        );
    }

    private static final String DB_UNAVAILABLE_MSG =
            "Student database is temporarily unavailable — check NEO4J_URI, NEO4J_USERNAME, and NEO4J_PASSWORD in Vercel Environment Variables.";
    private static final String DB_AUTH_MSG =
            "Student database rejected login — update NEO4J_PASSWORD in Vercel Environment Variables with your Neo4j AuraDB password and redeploy.";

    private ResponseEntity<Map<String, Object>> dbErrorResponse(Throwable ex) {
        Throwable cur = ex;
        while (cur != null) {
            if (cur instanceof AuthenticationException
                    || (cur.getMessage() != null && cur.getMessage().toLowerCase().contains("unauthorized due to authentication failure"))) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", DB_AUTH_MSG));
            }
            cur = cur.getCause();
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", DB_UNAVAILABLE_MSG));
    }

    @PostMapping("/google")
    public ResponseEntity<Map<String, Object>> googleLogin(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            return ResponseEntity.ok(
                    authService.loginWithGoogle(safe.get("credential"), googleClientId)
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(
                    authService.register(
                            safe.get("fullName"),
                            safe.get("email"),
                            safe.get("password")
                    )
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            return ResponseEntity.ok(
                    authService.login(safe.get("email"), safe.get("password"))
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            return ResponseEntity.ok(authService.requestPasswordReset(safe.get("email")));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            return ResponseEntity.ok(
                    authService.resetPassword(
                            safe.get("email"),
                            safe.get("resetCode"),
                            safe.get("newPassword")
                    )
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/set-password")
    public ResponseEntity<Map<String, Object>> setPassword(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) Map<String, String> body) {
        Map<String, String> safe = body == null ? Map.of() : body;
        try {
            Optional<Student> studentOpt = authService.resolveSession(authHeader);
            if (studentOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Please log in first."));
            }
            return ResponseEntity.ok(
                    authService.changePassword(
                            studentOpt.get(),
                            safe.get("currentPassword"),
                            safe.get("newPassword")
                    )
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        try {
            return authService.resolveSession(authHeader)
                    .map(s -> ResponseEntity.ok(Map.<String, Object>of("student", authService.publicProfile(s))))
                    .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not signed in.")));
        } catch (DataAccessException | TransactionException | Neo4jException ex) {
            return dbErrorResponse(ex);
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        try {
            authService.logout(authHeader);
        } catch (DataAccessException | TransactionException | Neo4jException ignored) {
            // Best-effort logout
        }
        return ResponseEntity.ok(Map.of("message", "Signed out."));
    }
}
