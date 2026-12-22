package com.unilens.backend.controller;

import com.unilens.backend.service.GraphService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = {
        "http://127.0.0.1:5500",
        "http://localhost:5500"
})
public class AiController {

    private final GraphService graphService;
    private final RestClient restClient;
    private final HttpClient httpClient;
    private final String aiBaseUrl;

    public AiController(
            GraphService graphService,
            @Value("${unilens.ai.url:http://127.0.0.1:8001}") String aiBaseUrl) {
        this.graphService = graphService;
        this.aiBaseUrl = aiBaseUrl.endsWith("/") ? aiBaseUrl.substring(0, aiBaseUrl.length() - 1) : aiBaseUrl;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(8));
        factory.setReadTimeout(Duration.ofSeconds(240));
        this.restClient = RestClient.builder().requestFactory(factory).build();

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    @GetMapping("/status")
    public ResponseEntity<Object> getStatus() {
        try {
            Object body = restClient.get()
                    .uri(aiBaseUrl + "/health")
                    .retrieve()
                    .body(Object.class);
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "aiServiceOnline", false,
                    "llmOnline", false,
                    "name", "Yumiko",
                    "error", "Yumiko is waking up or offline at " + aiBaseUrl
            ));
        }
    }

    @GetMapping("/documents")
    public ResponseEntity<Object> listDocuments() {
        try {
            Object body = restClient.get()
                    .uri(aiBaseUrl + "/documents")
                    .retrieve()
                    .body(Object.class);
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.ok(Map.of("documents", List.of(), "offline", true));
        }
    }

    @PostMapping(value = "/upload-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Object> uploadPdf(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please pick a non-empty PDF file."));
        }
        String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("document.pdf");
        if (!originalName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Only .pdf files are supported."));
        }

        try {
            byte[] bytes = file.getBytes();
            ByteArrayResource resource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return originalName;
                }
            };

            MultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
            multipart.add("file", resource);

            Object response = restClient.post()
                    .uri(aiBaseUrl + "/upload-pdf")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(multipart)
                    .retrieve()
                    .body(Object.class);

            return ResponseEntity.ok(response);
        } catch (IOException ioEx) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Could not read PDF: " + ioEx.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Yumiko's PDF reader is offline right now."));
        }
    }

    @DeleteMapping("/documents/{docId}")
    public ResponseEntity<Object> deleteDocument(@PathVariable String docId) {
        try {
            Object body = restClient.delete()
                    .uri(aiBaseUrl + "/documents/" + docId)
                    .retrieve()
                    .body(Object.class);
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Could not remove document from Yumiko's library."));
        }
    }

    /**
     * Ultra-fast Neo4j lookup (< 300ms) so Yumiko's chat immediately shows
     * accurate, location-filtered colleges & budget note while she streams her reply!
     */
    @PostMapping("/match-fast")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> matchFast(@RequestBody Map<String, Object> body) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        if (question.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
        }

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> colleges = ("pdf".equalsIgnoreCase(mode) || pq.isGreeting)
                ? List.of()
                : graphService.findMatchingColleges(pq, 6);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("question", question);
        out.put("isGreeting", pq.isGreeting);
        out.put("budgetText", pq.budgetText);
        out.put("locations", pq.locations);
        out.put("streamTerms", pq.streamTerms);
        out.put("keywords", pq.displayKeywords);
        out.put("colleges", colleges);
        out.put("pdfCitations", List.of());

        if (pq.budgetText != null && !pq.isGreeting) {
            out.put("budgetNote",
                    "Heads up: AISHE directory records don't store exact tuition fees, so I can't verify the " +
                    pq.budgetText + " budget from the database alone. Government colleges are usually well under that — always double-check current fees on the official site.");
        }

        // Grab quick PDF snippets in milliseconds without waiting for LLM
        if (!"off".equalsIgnoreCase(mode) && !pq.isGreeting) {
            try {
                Map<String, Object> pdfRes = restClient.post()
                        .uri(aiBaseUrl + "/retrieve-pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("question", question))
                        .retrieve()
                        .body(Map.class);
                if (pdfRes != null && pdfRes.get("pdfCitations") != null) {
                    out.put("pdfCitations", pdfRes.get("pdfCitations"));
                }
            } catch (Exception ignored) {
                // Non-fatal: chat continues cleanly without PDF snippets
            }
        }

        return ResponseEntity.ok(out);
    }

    /**
     * Real-time Server-Sent Events streaming chat straight from Yumiko (llama-server -> ai_service -> Spring Boot -> Browser).
     */
    @PostMapping(value = "/chat-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> chatStream(@RequestBody Map<String, Object> body) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> candidates = ("pdf".equalsIgnoreCase(mode) || pq.isGreeting)
                ? List.of()
                : graphService.findMatchingColleges(pq, 5);

        String jsonPayload = buildStreamPayloadJson(question, mode, pq.budgetText, candidates, body);

        StreamingResponseBody stream = outputStream -> {
            try {
                // Flush initial SSE keep-alive comment immediately so proxy/browser keep the stream open
                outputStream.write(": yumiko-connected\n\n".getBytes(StandardCharsets.UTF_8));
                outputStream.flush();

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(aiBaseUrl + "/chat-stream"))
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(240))
                        .POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<InputStream> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream is = resp.body()) {
                    byte[] buf = new byte[1024];
                    int n;
                    while ((n = is.read(buf)) != -1) {
                        outputStream.write(buf, 0, n);
                        outputStream.flush();
                    }
                }
            } catch (Exception ex) {
                String msg = "data: {\"delta\":\"Oops, my brain took a quick nap while thinking — you can still browse the verified matches above!\",\"done\":true}\n\n";
                outputStream.write(msg.getBytes(StandardCharsets.UTF_8));
                outputStream.flush();
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(stream);
    }

    @PostMapping("/ask")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> ask(@RequestBody Map<String, Object> body) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        if (question.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please enter a message."));
        }

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> candidates = ("pdf".equalsIgnoreCase(mode) || pq.isGreeting)
                ? List.of()
                : graphService.findMatchingColleges(pq, 6);

        Map<String, Object> aiPayload = new LinkedHashMap<>();
        aiPayload.put("question", question);
        aiPayload.put("mode", mode);
        aiPayload.put("budgetText", pq.budgetText);
        aiPayload.put("keywords", pq.displayKeywords);
        aiPayload.put("candidates", candidates);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("keywords", pq.displayKeywords);
        result.put("budgetText", pq.budgetText);
        result.put("colleges", candidates);

        try {
            Map<String, Object> aiResponse = restClient.post()
                    .uri(aiBaseUrl + "/ask")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(aiPayload)
                    .retrieve()
                    .body(Map.class);

            if (aiResponse != null) {
                result.putAll(aiResponse);
                result.put("colleges", candidates);
            }
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            result.put("answer", null);
            result.put("llmUsed", false);
            result.put("pdfCitations", List.of());
            result.put("warning", "Yumiko took too long to reply on CPU — here are your verified Neo4j matches!");
            return ResponseEntity.ok(result);
        }
    }

    /** Minimal zero-dependency JSON serializer for forwarding to ai_service.py */
    private String buildStreamPayloadJson(
            String question,
            String mode,
            String budgetText,
            List<Map<String, Object>> candidates,
            Map<String, Object> body) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"question\":").append(jStr(question)).append(',');
        sb.append("\"mode\":").append(jStr(mode)).append(',');
        sb.append("\"budgetText\":").append(budgetText == null ? "null" : jStr(budgetText)).append(',');

        sb.append("\"candidates\":[");
        for (int i = 0; i < candidates.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(toJson(candidates.get(i)));
        }
        sb.append("],");

        Object hist = body == null ? null : body.get("history");
        sb.append("\"history\":").append(toJson(hist instanceof List ? hist : List.of()));
        sb.append('}');
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private String toJson(Object obj) {
        if (obj == null) return "null";
        if (obj instanceof Boolean || obj instanceof Number) return obj.toString();
        if (obj instanceof String s) return jStr(s);
        if (obj instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(jStr(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if (obj instanceof Collection<?> col) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : col) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(item));
            }
            return sb.append(']').toString();
        }
        return jStr(String.valueOf(obj));
    }

    private String jStr(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }
}
