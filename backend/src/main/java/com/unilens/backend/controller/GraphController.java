package com.unilens.backend.controller;

import com.unilens.backend.service.GraphService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/graph")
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
