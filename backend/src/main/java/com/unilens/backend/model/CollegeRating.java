
package com.unilens.backend.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Property;

@Node("CollegeRating")
public class CollegeRating {

    @Id
    private String id;

    @Property("college_aishe_code")
    private String collegeAisheCode;

    private String category;

    private Double score;

    private Double confidence;

    private Integer evidenceCount;

    private String status;

    private String lastUpdated;

    public CollegeRating() {
    }

    public CollegeRating(
            String id,
            String collegeAisheCode,
            String category,
            Double score,
            Double confidence,
            Integer evidenceCount,
            String status,
            String lastUpdated) {
        this.id = id;
        this.collegeAisheCode = collegeAisheCode;
        this.category = category;
        this.score = score;
        this.confidence = confidence;
        this.evidenceCount = evidenceCount;
        this.status = status;
        this.lastUpdated = lastUpdated;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCollegeAisheCode() {
        return collegeAisheCode;
    }

    public void setCollegeAisheCode(String collegeAisheCode) {
        this.collegeAisheCode = collegeAisheCode;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public Integer getEvidenceCount() {
        return evidenceCount;
    }

    public void setEvidenceCount(Integer evidenceCount) {
        this.evidenceCount = evidenceCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
