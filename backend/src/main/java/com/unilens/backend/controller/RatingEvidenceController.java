
package com.unilens.backend.controller;

import com.unilens.backend.model.RatingEvidence;
import com.unilens.backend.service.RatingEvidenceService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/dev/rating-evidence")
@ConditionalOnProperty(name = "unilens.dev-endpoints.enabled", havingValue = "true", matchIfMissing = false)
public class RatingEvidenceController {

    private final RatingEvidenceService evidenceService;

    public RatingEvidenceController(
            RatingEvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @PostMapping("/test")
    public RatingEvidence saveTestEvidence() {
        RatingEvidence evidence = new RatingEvidence();

        evidence.setId(UUID.randomUUID().toString());
        evidence.setCollegeAisheCode("C-10342");
        evidence.setCategory("infrastructure");
        evidence.setSourceName("UniLens development test");
        evidence.setSourceUrl("https://example.com/test");
        evidence.setEvidenceType("TEST");
        evidence.setSummary(
                "Test record only; not a real college assessment.");
        evidence.setSentiment("NEUTRAL");
        evidence.setScore(3.0);
        evidence.setConfidence(0.0);
        evidence.setCollectedAt(LocalDate.now());
        evidence.setStatus("PENDING");

        return evidenceService.saveEvidence(evidence);
    }

    @GetMapping
    public List<RatingEvidence> getTestEvidence() {
        return evidenceService.getEvidenceForCollege("C-10342")
                .stream()
                .filter(e -> "TEST".equals(e.getEvidenceType()))
                .toList();
    }
}
