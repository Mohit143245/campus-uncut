package com.unilens.backend.dto;

public class ReviewSubmissionRequest {

    private String collegeAisheCode;
    private String courseName;
    private String enrollmentStatus; // CURRENTLY_STUDYING or ALUMNI
    private String batchYear;
    private Boolean declarationAccepted;

    private Double overallRating;
    private Double placementScore;
    private Double labsScore;
    private Double facultyScore;
    private Double studentSupportScore;
    private Double infrastructureScore;

    private String practicalRealitySummary;
    private String strengthsComplaints;

    public ReviewSubmissionRequest() {
    }

    public String getCollegeAisheCode() {
        return collegeAisheCode;
    }

    public void setCollegeAisheCode(String collegeAisheCode) {
        this.collegeAisheCode = collegeAisheCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getEnrollmentStatus() {
        return enrollmentStatus;
    }

    public void setEnrollmentStatus(String enrollmentStatus) {
        this.enrollmentStatus = enrollmentStatus;
    }

    public String getBatchYear() {
        return batchYear;
    }

    public void setBatchYear(String batchYear) {
        this.batchYear = batchYear;
    }

    public Boolean getDeclarationAccepted() {
        return declarationAccepted;
    }

    public void setDeclarationAccepted(Boolean declarationAccepted) {
        this.declarationAccepted = declarationAccepted;
    }

    public Double getOverallRating() {
        return overallRating;
    }

    public void setOverallRating(Double overallRating) {
        this.overallRating = overallRating;
    }

    public Double getPlacementScore() {
        return placementScore;
    }

    public void setPlacementScore(Double placementScore) {
        this.placementScore = placementScore;
    }

    public Double getLabsScore() {
        return labsScore;
    }

    public void setLabsScore(Double labsScore) {
        this.labsScore = labsScore;
    }

    public Double getFacultyScore() {
        return facultyScore;
    }

    public void setFacultyScore(Double facultyScore) {
        this.facultyScore = facultyScore;
    }

    public Double getStudentSupportScore() {
        return studentSupportScore;
    }

    public void setStudentSupportScore(Double studentSupportScore) {
        this.studentSupportScore = studentSupportScore;
    }

    public Double getInfrastructureScore() {
        return infrastructureScore;
    }

    public void setInfrastructureScore(Double infrastructureScore) {
        this.infrastructureScore = infrastructureScore;
    }

    public String getPracticalRealitySummary() {
        return practicalRealitySummary;
    }

    public void setPracticalRealitySummary(String practicalRealitySummary) {
        this.practicalRealitySummary = practicalRealitySummary;
    }

    public String getStrengthsComplaints() {
        return strengthsComplaints;
    }

    public void setStrengthsComplaints(String strengthsComplaints) {
        this.strengthsComplaints = strengthsComplaints;
    }
}