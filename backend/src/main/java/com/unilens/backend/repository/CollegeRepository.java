
package com.unilens.backend.repository;

import com.unilens.backend.model.College;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CollegeRepository extends Neo4jRepository<College, String> {

    List<College> findByNameContainingIgnoreCase(String name);

    Page<College> findByNameContainingIgnoreCase(
            String name, Pageable pageable);

    List<College> findByStateIgnoreCase(String state);

    List<College> findByDistrictIgnoreCase(String district);
}
