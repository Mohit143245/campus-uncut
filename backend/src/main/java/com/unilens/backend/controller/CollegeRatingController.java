
package com.unilens.backend.controller;

import com.unilens.backend.service.CollegeRatingService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/colleges")
public class CollegeRatingController {

    private final CollegeRatingService ratingService;

    public CollegeRatingController(
            CollegeRatingService ratingService) {
        this.ratingService = ratingService;
    }

    @GetMapping("/{aisheCode}/ratings")
    public Map<String, Double> getRatings(
            @PathVariable String aisheCode) {
        return ratingService.getCategoryRatings(aisheCode);
    }
}
