
package com.unilens.backend.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Property;

import java.time.LocalDate;

@Node("RatingEvidence")
public class RatingEvidence {

    @Id
    private String id;

    private String collegeAisheCode;
    private String category;
    private String sourceName;
    private String sourceUrl;
    private String evidenceType;
    private String summary;
    private String sentiment;
    private Double score;
    private Double confidence;

    @Property("collected_at")
    private LocalDate collectedAt;

    private String status;
    private String submittedByEmail;
    private String submittedByName;

    public RatingEvidence() {
    }

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCollegeAisheCode() { return collegeAisheCode; }
    public void setCollegeAisheCode(String collegeAisheCode) {
        this.collegeAisheCode = collegeAisheCode;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public String getEvidenceType() { return evidenceType; }
    public void setEvidenceType(String evidenceType) {
        this.evidenceType = evidenceType;
    }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getSentiment() { return sentiment; }
    public void setSentiment(String sentiment) { this.sentiment = sentiment; }

    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }

    public Double getConfidence() { return confidence; }
    public void setConfidence(Double confidence) { this.confidence = confidence; }

    public LocalDate getCollectedAt() { return collectedAt; }
    public void setCollectedAt(LocalDate collectedAt) {
        this.collectedAt = collectedAt;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSubmittedByEmail() { return submittedByEmail; }
    public void setSubmittedByEmail(String submittedByEmail) { this.submittedByEmail = submittedByEmail; }

    public String getSubmittedByName() { return submittedByName; }
    public void setSubmittedByName(String submittedByName) { this.submittedByName = submittedByName; }
}
