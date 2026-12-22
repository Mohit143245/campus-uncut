package com.unilens.backend.repository;

import com.unilens.backend.model.StudentReview;
import org.springframework.data.neo4j.repository.Neo4jRepository;

import java.util.List;

public interface StudentReviewRepository extends Neo4jRepository<StudentReview, String> {
    List<StudentReview> findByCollegeAisheCode(String collegeAisheCode);
    List<StudentReview> findByReviewerEmail(String reviewerEmail);
}
