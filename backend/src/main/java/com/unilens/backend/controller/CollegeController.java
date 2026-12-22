package com.unilens.backend.controller;

import com.unilens.backend.service.CollegeService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = {
    "http://127.0.0.1:5500",
    "http://localhost:5500"
})
@RestController
@RequestMapping("/api/colleges")
public class CollegeController {

    private final CollegeService collegeService;

    public CollegeController(CollegeService collegeService) {
        this.collegeService = collegeService;
    }

    @GetMapping("/count")
    public long getCollegeCount() {
        return collegeService.getCollegeCount();
    }

    @GetMapping("/search")
    public List<Map<String, Object>> searchColleges(
            @RequestParam String name,
            @RequestParam(defaultValue = "all") String type) {
        return collegeService.searchInstitutions(name, type);
    }

    @GetMapping("/search/page")
    public Map<String, Object> searchCollegesPaginated(
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "all") String type) {

        return collegeService.searchInstitutionsPaginated(name, page, size, type);
    }

    @GetMapping("/state")
    public List<Map<String, Object>> getCollegesByState(
            @RequestParam String state,
            @RequestParam(defaultValue = "all") String type) {
        return collegeService.getInstitutionsByState(state, type);
    }

    @GetMapping("/district")
    public List<Map<String, Object>> getCollegesByDistrict(@RequestParam String district) {
        return collegeService.getInstitutionsByDistrict(district);
    }

    @GetMapping("/page")
    public Map<String, Object> getCollegesPaginated(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "all") String type) {

        return collegeService.getInstitutionsPaginated(page, size, type);
    }

    @GetMapping("/{aisheCode}")
    public ResponseEntity<Map<String, Object>> getCollegeByCode(@PathVariable String aisheCode) {
        return collegeService.getInstitutionByCode(aisheCode)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
