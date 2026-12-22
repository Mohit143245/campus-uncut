package com.unilens.backend.repository;

import com.unilens.backend.model.Student;
import org.springframework.data.neo4j.repository.Neo4jRepository;

import java.util.Optional;

public interface StudentRepository extends Neo4jRepository<Student, String> {
    Optional<Student> findBySessionToken(String sessionToken);
}
