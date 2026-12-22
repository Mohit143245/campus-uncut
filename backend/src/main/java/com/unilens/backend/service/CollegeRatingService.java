
package com.unilens.backend.service;

import com.unilens.backend.model.RatingEvidence;
import com.unilens.backend.repository.RatingEvidenceRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CollegeRatingService {

    private final RatingEvidenceRepository evidenceRepository;

    public CollegeRatingService(
            RatingEvidenceRepository evidenceRepository) {
        this.evidenceRepository = evidenceRepository;
    }

    public Map<String, Double> getCategoryRatings(
            String collegeAisheCode) {
        try {
            List<RatingEvidence> approvedEvidence =
                    evidenceRepository
                            .findByCollegeAisheCodeAndStatus(
                                    collegeAisheCode, "APPROVED");

            return approvedEvidence.stream()
                    .filter(e -> e.getCategory() != null)
                    .filter(e -> e.getScore() != null)
                    .filter(e -> e.getScore() >= 1.0
                            && e.getScore() <= 5.0)
                    .collect(Collectors.groupingBy(
                            RatingEvidence::getCategory,
                            Collectors.averagingDouble(
                                    RatingEvidence::getScore)
                    ));
        } catch (Exception ex) {
            return Map.of();
        }
    }
}
