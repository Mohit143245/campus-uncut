package com.unilens.backend.service;

import com.unilens.backend.dto.ReviewSubmissionRequest;
import com.unilens.backend.model.College;
import com.unilens.backend.model.RatingEvidence;
import com.unilens.backend.model.StudentReview;
import com.unilens.backend.model.University;
import com.unilens.backend.repository.CollegeRepository;
import com.unilens.backend.repository.RatingEvidenceRepository;
import com.unilens.backend.repository.StudentReviewRepository;
import com.unilens.backend.repository.UniversityRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewSubmissionService {

    private final CollegeRepository collegeRepository;
    private final UniversityRepository universityRepository;
    private final RatingEvidenceRepository evidenceRepository;
    private final StudentReviewRepository reviewRepository;

    public ReviewSubmissionService(
            CollegeRepository collegeRepository,
            UniversityRepository universityRepository,
            RatingEvidenceRepository evidenceRepository,
            StudentReviewRepository reviewRepository) {
        this.collegeRepository = collegeRepository;
        this.universityRepository = universityRepository;
        this.evidenceRepository = evidenceRepository;
        this.reviewRepository = reviewRepository;
    }

    @Transactional
    public Map<String, Object> submitReview(
            ReviewSubmissionRequest request,
            String submittedByEmail,
            String submittedByName) {

        if (request == null) {
            throw new IllegalArgumentException("Review data is required.");
        }

        String collegeCode = clean(request.getCollegeAisheCode());
        if (collegeCode == null) {
            throw new IllegalArgumentException("Select a valid college.");
        }

        String instCode;
        String instName;
        String instDistrict;
        String instState;

        Optional<College> collegeOpt = collegeRepository.findById(collegeCode);
        if (collegeOpt.isPresent()) {
            College c = collegeOpt.get();
            instCode = c.getAisheCode();
            instName = c.getName();
            instDistrict = c.getDistrict();
            instState = c.getState();
        } else {
            University u = universityRepository.findById(collegeCode)
                    .orElseThrow(() -> new IllegalArgumentException("College or University not found in the UniLens database."));
            instCode = u.getAisheCode();
            instName = u.getName();
            instDistrict = u.getDistrict();
            instState = u.getState();
        }

        String course = clean(request.getCourseName());
        if (course == null || course.length() < 2) {
            throw new IllegalArgumentException("Please enter the course you are studying or passed from.");
        }
        validateLength(course, 120, "Course name");

        String rawStatus = clean(request.getEnrollmentStatus());
        String enrollmentStatus;
        if ("ALUMNI".equalsIgnoreCase(rawStatus) || "PASSED_OUT".equalsIgnoreCase(rawStatus)) {
            enrollmentStatus = "ALUMNI";
        } else if ("CURRENTLY_STUDYING".equalsIgnoreCase(rawStatus) || "STUDYING".equalsIgnoreCase(rawStatus)) {
            enrollmentStatus = "CURRENTLY_STUDYING";
        } else {
            throw new IllegalArgumentException("Please confirm whether you are currently studying or passed out from this college.");
        }

        if (request.getDeclarationAccepted() != null && !request.getDeclarationAccepted()) {
            throw new IllegalArgumentException("Please confirm that you personally studied at this college in the selected course.");
        }

        String batchYear = clean(request.getBatchYear());
        validateLength(batchYear, 20, "Batch / Year");
        validateLength(request.getPracticalRealitySummary(), 2000, "Practical reality summary");
        validateLength(request.getStrengthsComplaints(), 2000, "Strengths and complaints");

        String practical = clean(request.getPracticalRealitySummary());
        String strengths = clean(request.getStrengthsComplaints());
        if (practical == null && strengths == null) {
            throw new IllegalArgumentException("Provide at least one written observation.");
        }

        Map<String, Double> ratings = new LinkedHashMap<>();
        ratings.put("overall", request.getOverallRating());
        ratings.put("placements", request.getPlacementScore());
        ratings.put("labs_practical", request.getLabsScore());
        ratings.put("faculty", request.getFacultyScore());
        ratings.put("student_support", request.getStudentSupportScore());
        ratings.put("infrastructure", request.getInfrastructureScore());

        for (Map.Entry<String, Double> entry : ratings.entrySet()) {
            Double score = entry.getValue();
            if (score == null || !Double.isFinite(score) || score < 1.0 || score > 5.0) {
                throw new IllegalArgumentException("Every rating must be between 1 and 5.");
            }
        }

        // Anti-fake duplicate check: one review per student email per college/university + course
        if (submittedByEmail != null) {
            List<StudentReview> existing = reviewRepository.findByReviewerEmail(submittedByEmail);
            boolean duplicate = existing.stream().anyMatch(r ->
                    instCode.equalsIgnoreCase(r.getCollegeAisheCode())
                    && course.equalsIgnoreCase(r.getCourseName()));
            if (duplicate) {
                throw new IllegalArgumentException(
                        "You have already submitted a review for this institution and course. This helps keep UniLens free of duplicate or fake reviews.");
            }
        }

        String submissionId = UUID.randomUUID().toString();
        String location = Arrays.asList(instDistrict, instState).stream()
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(", "));

        // 1. Save public StudentReview node (ONLY reviewerName is ever exposed publicly)
        StudentReview review = new StudentReview();
        review.setId(submissionId);
        review.setCollegeAisheCode(instCode);
        review.setCollegeName(instName);
        review.setCollegeLocation(location.isEmpty() ? "India" : location);
        review.setReviewerName(clean(submittedByName) == null ? "Verified Student" : submittedByName.trim());
        review.setReviewerEmail(submittedByEmail);
        review.setEnrollmentStatus(enrollmentStatus);
        review.setCourseName(course);
        review.setBatchYear(batchYear);
        review.setDeclarationAccepted(true);
        review.setOverallRating(request.getOverallRating());
        review.setPlacementScore(request.getPlacementScore());
        review.setLabsScore(request.getLabsScore());
        review.setFacultyScore(request.getFacultyScore());
        review.setStudentSupportScore(request.getStudentSupportScore());
        review.setInfrastructureScore(request.getInfrastructureScore());
        review.setPracticalRealitySummary(practical);
        review.setStrengthsComplaints(strengths);
        review.setAgreeCount(0);
        review.setAgreedByEmails(new ArrayList<>());
        review.setStatus("PUBLISHED");
        review.setCreatedAt(Instant.now().toString());
        reviewRepository.save(review);

        // 2. Also create 6 RatingEvidence nodes (PENDING moderation for official rating averages)
        String summary =
                "Course: " + course + " (" + ("ALUMNI".equals(enrollmentStatus) ? "Passed Out" : "Currently Studying") + ")"
                + "\nPractical reality: " + (practical == null ? "Not provided" : practical)
                + "\nStrengths / complaints: " + (strengths == null ? "Not provided" : strengths);

        for (Map.Entry<String, Double> entry : ratings.entrySet()) {
            RatingEvidence evidence = new RatingEvidence();
            evidence.setId(submissionId + "-" + entry.getKey());
            evidence.setCollegeAisheCode(instCode);
            evidence.setCategory(entry.getKey());
            evidence.setSourceName("UniLens student submission");
            evidence.setSourceUrl(null);
            evidence.setEvidenceType("STUDENT_REVIEW");
            evidence.setSummary(summary);
            evidence.setSentiment(null);
            evidence.setScore(entry.getValue());
            evidence.setConfidence(0.0);
            evidence.setCollectedAt(LocalDate.now());
            evidence.setStatus("PENDING");
            evidence.setSubmittedByEmail(submittedByEmail);
            evidence.setSubmittedByName(review.getReviewerName());
            evidenceRepository.save(evidence);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reviewId", submissionId);
        result.put("evidenceRecordsCreated", ratings.size());
        result.put("review", toPublicMap(review, submittedByEmail));
        return result;
    }

    public List<Map<String, Object>> getPublicReviews(
            String collegeAisheCode,
            String course,
            String status,
            String query,
            String sort,
            String viewerEmail) {

        List<StudentReview> base = (collegeAisheCode != null && !collegeAisheCode.isBlank())
                ? reviewRepository.findByCollegeAisheCode(collegeAisheCode.trim())
                : reviewRepository.findAll();

        String courseFilter = clean(course);
        String statusFilter = clean(status);
        String qFilter = clean(query);

        List<StudentReview> filtered = base.stream()
                .filter(r -> courseFilter == null || "all".equalsIgnoreCase(courseFilter)
                        || (r.getCourseName() != null && r.getCourseName().toLowerCase(Locale.ROOT).contains(courseFilter.toLowerCase(Locale.ROOT))))
                .filter(r -> statusFilter == null || "all".equalsIgnoreCase(statusFilter)
                        || statusFilter.equalsIgnoreCase(r.getEnrollmentStatus()))
                .filter(r -> qFilter == null || matchesQuery(r, qFilter.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());

        String sortKey = sort == null ? "newest" : sort.toLowerCase(Locale.ROOT);
        switch (sortKey) {
            case "agreed" -> filtered.sort(
                    Comparator.comparingInt(StudentReview::getAgreeCount).reversed()
                            .thenComparing(r -> Optional.ofNullable(r.getCreatedAt()).orElse(""), Comparator.reverseOrder()));
            case "rating" -> filtered.sort(
                    Comparator.comparingDouble((StudentReview r) -> Optional.ofNullable(r.getOverallRating()).orElse(0.0)).reversed()
                            .thenComparingInt(StudentReview::getAgreeCount).reversed());
            default -> filtered.sort(
                    Comparator.comparing((StudentReview r) -> Optional.ofNullable(r.getCreatedAt()).orElse(""), Comparator.reverseOrder()));
        }

        return filtered.stream()
                .map(r -> toPublicMap(r, viewerEmail))
                .collect(Collectors.toList());
    }

    public List<String> getDistinctCourses() {
        return reviewRepository.findAll().stream()
                .map(StudentReview::getCourseName)
                .filter(c -> c != null && !c.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> toggleAgree(String reviewId, String voterEmail) {
        if (voterEmail == null || voterEmail.isBlank()) {
            throw new IllegalArgumentException("Please sign in to agree with a student review.");
        }
        StudentReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found."));

        if (voterEmail.equalsIgnoreCase(review.getReviewerEmail())) {
            throw new IllegalArgumentException("You cannot agree with your own review.");
        }

        String normalized = voterEmail.trim().toLowerCase(Locale.ROOT);
        List<String> voters = new ArrayList<>(review.getAgreedByEmails());
        boolean agreed;
        if (voters.stream().anyMatch(e -> e.equalsIgnoreCase(normalized))) {
            voters.removeIf(e -> e.equalsIgnoreCase(normalized));
            agreed = false;
        } else {
            voters.add(normalized);
            agreed = true;
        }

        review.setAgreedByEmails(voters);
        review.setAgreeCount(voters.size());
        reviewRepository.save(review);

        return Map.of(
                "reviewId", review.getId(),
                "agreeCount", review.getAgreeCount(),
                "viewerAgreed", agreed
        );
    }

    /**
     * Strictly maps a StudentReview to public-safe fields.
     * NEVER exposes reviewerEmail or agreedByEmails!
     */
    private Map<String, Object> toPublicMap(StudentReview r, String viewerEmail) {
        boolean viewerAgreed = viewerEmail != null && !viewerEmail.isBlank()
                && r.getAgreedByEmails().stream().anyMatch(e -> e.equalsIgnoreCase(viewerEmail));
        boolean isOwn = viewerEmail != null && !viewerEmail.isBlank()
                && viewerEmail.equalsIgnoreCase(r.getReviewerEmail());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("collegeAisheCode", r.getCollegeAisheCode());
        m.put("collegeName", r.getCollegeName());
        m.put("collegeLocation", r.getCollegeLocation());
        m.put("reviewerName", r.getReviewerName() == null ? "Verified Student" : r.getReviewerName());
        m.put("enrollmentStatus", r.getEnrollmentStatus());
        m.put("courseName", r.getCourseName());
        m.put("batchYear", r.getBatchYear());
        m.put("overallRating", r.getOverallRating());
        m.put("placementScore", r.getPlacementScore());
        m.put("labsScore", r.getLabsScore());
        m.put("facultyScore", r.getFacultyScore());
        m.put("studentSupportScore", r.getStudentSupportScore());
        m.put("infrastructureScore", r.getInfrastructureScore());
        m.put("practicalRealitySummary", r.getPracticalRealitySummary());
        m.put("strengthsComplaints", r.getStrengthsComplaints());
        m.put("agreeCount", r.getAgreeCount());
        m.put("viewerAgreed", viewerAgreed);
        m.put("isOwnReview", isOwn);
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private boolean matchesQuery(StudentReview r, String q) {
        String blob = String.join(" ",
                Optional.ofNullable(r.getCollegeName()).orElse(""),
                Optional.ofNullable(r.getCollegeLocation()).orElse(""),
                Optional.ofNullable(r.getCourseName()).orElse(""),
                Optional.ofNullable(r.getReviewerName()).orElse(""),
                Optional.ofNullable(r.getPracticalRealitySummary()).orElse(""),
                Optional.ofNullable(r.getStrengthsComplaints()).orElse("")
        ).toLowerCase(Locale.ROOT);
        return blob.contains(q);
    }

    private String clean(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private void validateLength(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new IllegalArgumentException(field + " cannot exceed " + max + " characters.");
        }
    }
}
