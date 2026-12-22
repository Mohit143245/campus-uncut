package com.unilens.backend.controller;

import com.unilens.backend.dto.ReviewSubmissionRequest;
import com.unilens.backend.model.Student;
import com.unilens.backend.service.AuthService;
import com.unilens.backend.service.ReviewSubmissionService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/reviews")
public class ReviewSubmissionController {

    private final ReviewSubmissionService reviewService;
    private final AuthService authService;

    public ReviewSubmissionController(
            ReviewSubmissionService reviewService,
            AuthService authService) {
        this.reviewService = reviewService;
        this.authService = authService;
    }

    @GetMapping("/public")
    public Map<String, Object> getPublicReviews(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(required = false) String collegeAisheCode,
            @RequestParam(required = false) String course,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "newest") String sort) {
        try {
            String viewerEmail = authService.resolveSession(authHeader)
                    .map(Student::getEmail)
                    .orElse(null);

            List<Map<String, Object>> reviews = reviewService.getPublicReviews(
                    collegeAisheCode, course, status, q, sort, viewerEmail
            );
            return Map.of(
                    "reviews", reviews,
                    "total", reviews.size()
            );
        } catch (Exception ex) {
            return Map.of(
                    "reviews", List.of(),
                    "total", 0,
                    "dbOffline", true
            );
        }
    }

    @GetMapping("/courses")
    public Map<String, Object> getCourses() {
        try {
            return Map.of("courses", reviewService.getDistinctCourses());
        } catch (Exception ex) {
            return Map.of("courses", List.of(), "dbOffline", true);
        }
    }

    @PostMapping("/{reviewId}/agree")
    public ResponseEntity<Map<String, Object>> toggleAgree(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable String reviewId) {

        Optional<Student> studentOpt = authService.resolveSession(authHeader);
        if (studentOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("error", "Please sign in with your student account to agree with a review.")
            );
        }

        try {
            return ResponseEntity.ok(reviewService.toggleAgree(reviewId, studentOpt.get().getEmail()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> submitReview(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody ReviewSubmissionRequest request) {

        Optional<Student> studentOpt = authService.resolveSession(authHeader);
        if (studentOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("error", "Please sign in with your student account before submitting a review.")
            );
        }

        try {
            Student student = studentOpt.get();
            Map<String, Object> saved = reviewService.submitReview(
                    request, student.getEmail(), student.getFullName()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "message", "Your review is now live on the Student Reviews page! Rating averages update after moderation.",
                    "status", "PUBLISHED",
                    "reviewId", saved.get("reviewId"),
                    "evidenceRecordsCreated", saved.get("evidenceRecordsCreated"),
                    "review", saved.get("review")
            ));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", exception.getMessage())
            );
        }
    }
}
