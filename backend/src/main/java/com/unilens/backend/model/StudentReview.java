package com.unilens.backend.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

import java.util.ArrayList;
import java.util.List;

@Node("StudentReview")
public class StudentReview {

    @Id
    private String id;

    private String collegeAisheCode;
    private String collegeName;
    private String collegeLocation;

    // Public reviewer display name ONLY (email is strictly private and never returned publicly)
    private String reviewerName;
    private String reviewerEmail;

    // Enrollment authenticity fields
    private String enrollmentStatus; // CURRENTLY_STUDYING or ALUMNI
    private String courseName;
    private String batchYear;
    private Boolean declarationAccepted;

    // Six dimension scores (1.0 - 5.0)
    private Double overallRating;
    private Double placementScore;
    private Double labsScore;
    private Double facultyScore;
    private Double studentSupportScore;
    private Double infrastructureScore;

    // Written observations
    private String practicalRealitySummary;
    private String strengthsComplaints;

    // Peer agreement anti-fake signal
    private Integer agreeCount = 0;
    private List<String> agreedByEmails = new ArrayList<>();

    private String status; // PUBLISHED (community posted; RatingEvidence stays PENDING for moderation)
    private String createdAt;

    public StudentReview() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCollegeAisheCode() { return collegeAisheCode; }
    public void setCollegeAisheCode(String collegeAisheCode) { this.collegeAisheCode = collegeAisheCode; }

    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }

    public String getCollegeLocation() { return collegeLocation; }
    public void setCollegeLocation(String collegeLocation) { this.collegeLocation = collegeLocation; }

    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }

    public String getReviewerEmail() { return reviewerEmail; }
    public void setReviewerEmail(String reviewerEmail) { this.reviewerEmail = reviewerEmail; }

    public String getEnrollmentStatus() { return enrollmentStatus; }
    public void setEnrollmentStatus(String enrollmentStatus) { this.enrollmentStatus = enrollmentStatus; }

    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }

    public String getBatchYear() { return batchYear; }
    public void setBatchYear(String batchYear) { this.batchYear = batchYear; }

    public Boolean getDeclarationAccepted() { return declarationAccepted; }
    public void setDeclarationAccepted(Boolean declarationAccepted) { this.declarationAccepted = declarationAccepted; }

    public Double getOverallRating() { return overallRating; }
    public void setOverallRating(Double overallRating) { this.overallRating = overallRating; }

    public Double getPlacementScore() { return placementScore; }
    public void setPlacementScore(Double placementScore) { this.placementScore = placementScore; }

    public Double getLabsScore() { return labsScore; }
    public void setLabsScore(Double labsScore) { this.labsScore = labsScore; }

    public Double getFacultyScore() { return facultyScore; }
    public void setFacultyScore(Double facultyScore) { this.facultyScore = facultyScore; }

    public Double getStudentSupportScore() { return studentSupportScore; }
    public void setStudentSupportScore(Double studentSupportScore) { this.studentSupportScore = studentSupportScore; }

    public Double getInfrastructureScore() { return infrastructureScore; }
    public void setInfrastructureScore(Double infrastructureScore) { this.infrastructureScore = infrastructureScore; }

    public String getPracticalRealitySummary() { return practicalRealitySummary; }
    public void setPracticalRealitySummary(String practicalRealitySummary) { this.practicalRealitySummary = practicalRealitySummary; }

    public String getStrengthsComplaints() { return strengthsComplaints; }
    public void setStrengthsComplaints(String strengthsComplaints) { this.strengthsComplaints = strengthsComplaints; }

    public Integer getAgreeCount() { return agreeCount == null ? 0 : agreeCount; }
    public void setAgreeCount(Integer agreeCount) { this.agreeCount = agreeCount; }

    public List<String> getAgreedByEmails() {
        if (agreedByEmails == null) agreedByEmails = new ArrayList<>();
        return agreedByEmails;
    }
    public void setAgreedByEmails(List<String> agreedByEmails) { this.agreedByEmails = agreedByEmails; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
