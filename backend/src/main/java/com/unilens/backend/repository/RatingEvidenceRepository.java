
package com.unilens.backend.repository;

import com.unilens.backend.model.RatingEvidence;
import org.springframework.data.neo4j.repository.Neo4jRepository;

import java.util.List;

public interface RatingEvidenceRepository
        extends Neo4jRepository<RatingEvidence, String> {

    List<RatingEvidence> findByCollegeAisheCode(String collegeAisheCode);

    List<RatingEvidence> findByCollegeAisheCodeAndCategory(
            String collegeAisheCode,
            String category
    );

    List<RatingEvidence> findByCollegeAisheCodeAndStatus(
            String collegeAisheCode,
            String status
    );
}
