
package com.unilens.backend.repository;

import com.unilens.backend.model.CollegeRating;
import org.springframework.data.neo4j.repository.Neo4jRepository;

import java.util.List;
import java.util.Optional;

public interface CollegeRatingRepository
        extends Neo4jRepository<CollegeRating, String> {

    List<CollegeRating> findByCollegeAisheCode(String collegeAisheCode);

    Optional<CollegeRating> findByCollegeAisheCodeAndCategory(
            String collegeAisheCode,
            String category
    );
}
