package com.unilens.backend.repository;

import com.unilens.backend.model.University;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface UniversityRepository extends Neo4jRepository<University, String> {
}