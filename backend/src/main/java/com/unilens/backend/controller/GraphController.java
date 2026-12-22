package com.unilens.backend.controller;

import com.unilens.backend.service.GraphService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/graph")
@CrossOrigin(origins = {
        "http://127.0.0.1:5500",
        "http://localhost:5500"
})
public class GraphController {

    private final GraphService graphService;

    public GraphController(GraphService graphService) {
        this.graphService = graphService;
    }

    @GetMapping("/overview")
    public Map<String, Object> getOverview() {
        return graphService.getOverview();
    }

    @GetMapping("/college/{aisheCode}")
    public ResponseEntity<Map<String, Object>> getCollegeGraph(@PathVariable String aisheCode) {
        return graphService.getCollegeGraph(aisheCode)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
