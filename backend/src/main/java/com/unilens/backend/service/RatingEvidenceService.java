
package com.unilens.backend.service;

import com.unilens.backend.model.RatingEvidence;
import com.unilens.backend.repository.RatingEvidenceRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RatingEvidenceService {

    private final RatingEvidenceRepository evidenceRepository;

    public RatingEvidenceService(
            RatingEvidenceRepository evidenceRepository) {
        this.evidenceRepository = evidenceRepository;
    }

    public List<RatingEvidence> getEvidenceForCollege(
            String collegeAisheCode) {
        return evidenceRepository
                .findByCollegeAisheCode(collegeAisheCode);
    }

    public List<RatingEvidence> getEvidenceByCategory(
            String collegeAisheCode, String category) {
        return evidenceRepository
                .findByCollegeAisheCodeAndCategory(
                        collegeAisheCode, category);
    }

    public List<RatingEvidence> getEvidenceByStatus(
            String collegeAisheCode, String status) {
        return evidenceRepository
                .findByCollegeAisheCodeAndStatus(
                        collegeAisheCode, status);
    }

    public RatingEvidence saveEvidence(RatingEvidence evidence) {
        if (evidence == null
                || evidence.getCollegeAisheCode() == null
                || evidence.getCollegeAisheCode().isBlank()) {
            throw new IllegalArgumentException(
                    "College AISHE code is required.");
        }

        if (evidence.getCategory() == null
                || evidence.getCategory().isBlank()) {
            throw new IllegalArgumentException(
                    "Rating category is required.");
        }

        if (evidence.getId() == null
                || evidence.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Evidence ID is required.");
        }

        return evidenceRepository.save(evidence);
    }
}
