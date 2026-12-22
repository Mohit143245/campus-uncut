package com.unilens.backend.controller;

import com.unilens.backend.service.GraphService;
import com.unilens.backend.service.ReviewSubmissionService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private static final Pattern GREETING_HI = Pattern.compile("^(hi+|hey+|hello+|heyy+|yo+|sup+|namaste|good (morning|afternoon|evening))(\\s+yumiko)?$");
    private static final Pattern GREETING_WHO = Pattern.compile("(who are you|what is your name|what'?s your name|introduce yourself)");
    private static final Pattern GREETING_HOW = Pattern.compile("(how are you|how'?s it going|what'?s up)");
    private static final Pattern GREETING_THX = Pattern.compile("^(thanks|thank you|thx|ty)(\\s+yumiko)?$");
    private static final Pattern GREETING_BYE = Pattern.compile("^(bye+|goodbye|see ya|later)(\\s+yumiko)?$");

    private record CloudProvider(String name, String baseUrl, String model, String token) {}
    private record LastError(String provider, int status, String detail, long atMs) {}

    private final GraphService graphService;
    private final ReviewSubmissionService reviewService;
    private final RestClient restClient;
    private final HttpClient httpClient;
    private final String aiBaseUrl;
    private final String aiMode;
    private final String gatewayBaseUrl;
    private final String gatewayModel;
    private final AtomicReference<LastError> lastCloudError = new AtomicReference<>();

    public AiController(
            GraphService graphService,
            ReviewSubmissionService reviewService,
            @Value("${unilens.ai.url:http://127.0.0.1:8001}") String aiBaseUrl,
            @Value("${unilens.ai.mode:auto}") String aiMode,
            @Value("${unilens.ai.gateway.url:https://ai-gateway.vercel.sh/v1}") String gatewayBaseUrl,
            @Value("${unilens.ai.gateway.model:alibaba/qwen-3-14b}") String gatewayModel) {
        this.graphService = graphService;
        this.reviewService = reviewService;
        this.aiBaseUrl = trimSlash(aiBaseUrl);
        this.aiMode = aiMode == null ? "auto" : aiMode.trim().toLowerCase(Locale.ROOT);
        this.gatewayBaseUrl = trimSlash(gatewayBaseUrl);
        this.gatewayModel = (gatewayModel == null || gatewayModel.isBlank()) ? "alibaba/qwen-3-14b" : gatewayModel.trim();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(8));
        factory.setReadTimeout(Duration.ofSeconds(240));
        this.restClient = RestClient.builder().requestFactory(factory).build();

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        String s = url.trim();
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static String envTrim(String key) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    /**
     * Resolves an ordered failover list of configured cloud OpenAI-compatible AI providers.
     * Supports (zero code changes):
     *   1. AI_GATEWAY_API_KEY (+ optional AI_GATEWAY_URL, AI_GATEWAY_MODEL) — Vercel AI Gateway / custom
     *   2. GROQ_API_KEY (+ optional GROQ_MODEL) — Groq free tier (no card required)
     *   3. GEMINI_API_KEY (+ optional GEMINI_MODEL) — Google Gemini OpenAI-compatible free tier
     *   4. OPENROUTER_API_KEY (+ optional OPENROUTER_MODEL) — OpenRouter free models
     *   5. Vercel OIDC token (x-vercel-oidc-token / VERCEL_OIDC_TOKEN_FILE / VERCEL_OIDC_TOKEN) — fresh per request
     * Never caches or logs secrets.
     */
    private List<CloudProvider> resolveCloudProviders(String headerOidcToken) {
        List<CloudProvider> list = new ArrayList<>();

        String customKey = envTrim("AI_GATEWAY_API_KEY");
        if (customKey != null) {
            String providerName = gatewayBaseUrl.contains("groq.com") ? "groq"
                    : gatewayBaseUrl.contains("googleapis.com") ? "gemini"
                    : gatewayBaseUrl.contains("openrouter.ai") ? "openrouter"
                    : "vercel-ai-gateway";
            list.add(new CloudProvider(providerName, gatewayBaseUrl, gatewayModel, customKey));
        }

        String groqKey = envTrim("GROQ_API_KEY");
        if (groqKey != null) {
            String groqModel = Optional.ofNullable(envTrim("GROQ_MODEL")).orElse("qwen/qwen3.8-27b");
            list.add(new CloudProvider("groq", "https://api.groq.com/openai/v1", groqModel, groqKey));
        }

        String geminiKey = envTrim("GEMINI_API_KEY");
        if (geminiKey != null) {
            String geminiModel = Optional.ofNullable(envTrim("GEMINI_MODEL")).orElse("gemini-2.5-flash");
            list.add(new CloudProvider("gemini", "https://generativelanguage.googleapis.com/v1beta/openai", geminiModel, geminiKey));
        }

        String openRouterKey = envTrim("OPENROUTER_API_KEY");
        if (openRouterKey != null) {
            String orModel = Optional.ofNullable(envTrim("OPENROUTER_MODEL")).orElse("meta-llama/llama-3.3-70b-instruct:free");
            list.add(new CloudProvider("openrouter", "https://openrouter.ai/api/v1", orModel, openRouterKey));
        }

        String oidcToken = resolveOidcToken(headerOidcToken);
        if (oidcToken != null && customKey == null) {
            list.add(new CloudProvider("vercel-ai-gateway-oidc", gatewayBaseUrl, gatewayModel, oidcToken));
        }

        return list;
    }

    private String resolveOidcToken(String headerOidcToken) {
        if (headerOidcToken != null && !headerOidcToken.isBlank()) {
            return headerOidcToken.trim();
        }
        String oidcFile = envTrim("VERCEL_OIDC_TOKEN_FILE");
        if (oidcFile != null) {
            try {
                String content = Files.readString(Path.of(oidcFile), StandardCharsets.UTF_8).trim();
                if (!content.isBlank()) return content;
            } catch (Exception ignored) {
                // Fall through to env variable
            }
        }
        return envTrim("VERCEL_OIDC_TOKEN");
    }

    private boolean useCloudMode(String headerOidcToken) {
        if ("local".equals(aiMode)) return false;
        if ("gateway".equals(aiMode) || "cloud".equals(aiMode)) return true;
        return !resolveCloudProviders(headerOidcToken).isEmpty() || aiBaseUrl.isBlank();
    }

    private List<Map<String, Object>> safeFindColleges(GraphService.ParsedQuery pq, int limit, String mode) {
        if ("pdf".equalsIgnoreCase(mode) || pq.isGreeting) {
            return List.of();
        }
        try {
            return graphService.findMatchingColleges(pq, limit);
        } catch (Exception ex) {
            System.err.println("[Yumiko] Neo4j lookup unavailable: " + ex.getClass().getSimpleName());
            return List.of();
        }
    }

    @GetMapping({"/status", "/health"})
    public ResponseEntity<Object> getStatus(
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        if (useCloudMode(oidcHeader)) {
            List<CloudProvider> providers = resolveCloudProviders(oidcHeader);
            LastError recentErr = lastCloudError.get();
            boolean errIsRecent = recentErr != null && (System.currentTimeMillis() - recentErr.atMs()) < 60_000L;
            boolean hasApiKeyProvider = providers.stream().anyMatch(p -> !p.name().endsWith("-oidc"));

            Map<String, Object> status = new LinkedHashMap<>();
            status.put("aiServiceOnline", true);
            status.put("smartFallbackOnline", true);
            status.put("name", "Yumiko");
            status.put("documentsCount", 0);
            status.put("pdfSupported", true);

            if (providers.isEmpty()) {
                status.put("llmOnline", false);
                status.put("engine", "smart-fallback");
                status.put("note", "Add a free AI_GATEWAY_API_KEY, GROQ_API_KEY, or GEMINI_API_KEY for open-ended LLM chat.");
            } else {
                CloudProvider primary = providers.get(0);
                boolean healthy = !errIsRecent || (hasApiKeyProvider && !recentErr.provider().equals(primary.name()));
                status.put("llmOnline", healthy);
                status.put("engine", primary.name());
                status.put("model", primary.model());
                status.put("providerCount", providers.size());
                if (errIsRecent) {
                    status.put("lastErrorStatus", recentErr.status());
                    status.put("lastErrorProvider", recentErr.provider());
                }
            }
            return ResponseEntity.ok(status);
        }

        try {
            Object body = restClient.get()
                    .uri(aiBaseUrl + "/health")
                    .retrieve()
                    .body(Object.class);
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.ok(Map.of(
                    "aiServiceOnline", true,
                    "llmOnline", false,
                    "smartFallbackOnline", true,
                    "name", "Yumiko",
                    "engine", "smart-fallback",
                    "note", "Local AI server offline at " + aiBaseUrl + " — using Yumiko Smart Mode."
            ));
        }
    }

    @GetMapping("/documents")
    public ResponseEntity<Object> listDocuments(
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        if (useCloudMode(oidcHeader)) {
            return ResponseEntity.ok(Map.of("documents", List.of(), "cloudMode", true));
        }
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
    public ResponseEntity<Object> uploadPdf(
            @RequestParam("file") MultipartFile file,
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        if (useCloudMode(oidcHeader)) {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Please pick a non-empty PDF file."));
            }
            String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("document.pdf");
            if (!originalName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                return ResponseEntity.badRequest().body(Map.of("error", "Only .pdf files are supported."));
            }
            try {
                byte[] bytes = file.getBytes();
                return ResponseEntity.ok(extractPdfStateless(originalName, bytes));
            } catch (Exception ex) {
                System.err.println("[Yumiko] Cloud PDF extraction failed: " + ex.getClass().getSimpleName() + " " + ex.getMessage());
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Could not read PDF text: " + Optional.ofNullable(ex.getMessage()).orElse("invalid PDF")));
            }
        }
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
    public ResponseEntity<Object> deleteDocument(
            @PathVariable String docId,
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        if (useCloudMode(oidcHeader)) {
            return ResponseEntity.ok(Map.of("deleted", false, "cloudMode", true));
        }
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

    @PostMapping("/match-fast")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> matchFast(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        if (question.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
        }

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> colleges = safeFindColleges(pq, 6, mode);
        List<Map<String, Object>> studentReviews = safeFindStudentReviews(colleges, question, mode);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("question", question);
        out.put("isGreeting", pq.isGreeting);
        out.put("budgetText", pq.budgetText);
        out.put("locations", pq.locations);
        out.put("streamTerms", pq.streamTerms);
        out.put("keywords", pq.displayKeywords);
        out.put("colleges", colleges);
        out.put("studentReviews", studentReviews);
        out.put("pdfCitations", List.of());

        if (pq.budgetText != null && !pq.isGreeting) {
            out.put("budgetNote",
                    "Heads up: AISHE directory records don't store exact tuition fees, so I can't verify the " +
                    pq.budgetText + " budget from the database alone. Government colleges are usually well under that — always double-check current fees on the official site.");
        }

        List<Map<String, Object>> pdfCtx = extractPdfContext(body);
        if (!pdfCtx.isEmpty()) {
            out.put("pdfCitations", buildPdfCitations(pdfCtx));
        } else if (!useCloudMode(oidcHeader) && !"off".equalsIgnoreCase(mode) && !pq.isGreeting) {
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
                // Non-fatal
            }
        }

        return ResponseEntity.ok(out);
    }

    /**
     * Always-on SSE streaming endpoint for Yumiko:
     * 1. Instant warm replies for casual greetings
     * 2. Cloud failover chain (AI_GATEWAY_API_KEY -> GROQ_API_KEY -> GEMINI_API_KEY -> OPENROUTER_API_KEY -> Vercel OIDC)
     * 3. Local llama-server/ai_service.py on localhost
     * 4. Warm smart Neo4j/guidance fallback so Yumiko ALWAYS responds cleanly 24/7
     */
    @PostMapping(value = "/chat-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> chatStream(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> candidates = safeFindColleges(pq, 5, mode);
        List<Map<String, Object>> studentReviews = safeFindStudentReviews(candidates, question, mode);

        final boolean cloud = useCloudMode(oidcHeader);
        final List<CloudProvider> providers = cloud ? resolveCloudProviders(oidcHeader) : List.of();
        final String localPayload = cloud ? null : buildLocalStreamPayloadJson(question, mode, pq.budgetText, candidates, body);

        StreamingResponseBody stream = outputStream -> {
            outputStream.write(": yumiko-connected\n\n".getBytes(StandardCharsets.UTF_8));
            outputStream.flush();

            String instant = instantFriendlyReply(question);
            if (instant != null && cloud) {
                writeSseDelta(outputStream, instant, true);
                return;
            }

            if (cloud) {
                boolean streamed = streamWithFailover(outputStream, providers, question, mode, pq.budgetText, candidates, studentReviews, body);
                if (!streamed) {
                    writeSseDelta(outputStream, smartYumikoFallback(question, pq.budgetText, candidates), true);
                }
                return;
            }

            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(aiBaseUrl + "/chat-stream"))
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(240))
                        .POST(HttpRequest.BodyPublishers.ofString(localPayload, StandardCharsets.UTF_8))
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
                writeSseDelta(outputStream, smartYumikoFallback(question, pq.budgetText, candidates), true);
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(stream);
    }

    private boolean streamWithFailover(
            java.io.OutputStream outputStream,
            List<CloudProvider> providers,
            String question,
            String mode,
            String budgetText,
            List<Map<String, Object>> candidates,
            List<Map<String, Object>> studentReviews,
            Map<String, Object> body) throws IOException {
        for (CloudProvider provider : providers) {
            String payloadJson = buildCloudChatPayloadJson(provider.model(), question, mode, budgetText, candidates, studentReviews, body, true);
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(provider.baseUrl() + "/chat/completions"))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + provider.token())
                        .timeout(Duration.ofSeconds(60))
                        .POST(HttpRequest.BodyPublishers.ofString(payloadJson, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<InputStream> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    String errBody = readTruncated(resp.body(), 240);
                    lastCloudError.set(new LastError(provider.name(), resp.statusCode(), errBody, System.currentTimeMillis()));
                    System.err.println("[Yumiko] Provider " + provider.name() + " (" + provider.model() + ") returned HTTP " + resp.statusCode() + ": " + errBody);
                    continue;
                }

                boolean emittedAny = false;
                boolean inThink = false;
                StringBuilder pending = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty() || "[DONE]".equals(data)) break;

                        String delta = extractDeltaContent(data);
                        if (delta == null || delta.isEmpty()) continue;

                        pending.append(delta);
                        ThinkResult tr = filterThinkChunk(pending.toString(), inThink, false);
                        pending.setLength(0);
                        pending.append(tr.carry);
                        inThink = tr.inThink;

                        if (!tr.emit.isEmpty()) {
                            emittedAny = true;
                            writeSseDelta(outputStream, tr.emit, false);
                        }
                    }
                }

                ThinkResult tail = filterThinkChunk(pending.toString(), inThink, true);
                if (!tail.emit.isEmpty()) {
                    emittedAny = true;
                    writeSseDelta(outputStream, tail.emit, false);
                }

                if (emittedAny) {
                    lastCloudError.set(null);
                    writeSseDelta(outputStream, "", true);
                    return true;
                }
            } catch (Exception ex) {
                lastCloudError.set(new LastError(provider.name(), 0, ex.getClass().getSimpleName(), System.currentTimeMillis()));
                System.err.println("[Yumiko] Provider " + provider.name() + " failed: " + ex.getClass().getSimpleName());
            }
        }
        return false;
    }

    @PostMapping("/ask")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> ask(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "x-vercel-oidc-token", required = false) String oidcHeader) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", "")).trim();
        String mode = body == null ? "hybrid" : String.valueOf(body.getOrDefault("mode", "hybrid")).trim();

        if (question.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please enter a message."));
        }

        GraphService.ParsedQuery pq = graphService.parseQuery(question);
        List<Map<String, Object>> candidates = safeFindColleges(pq, 6, mode);
        List<Map<String, Object>> studentReviews = safeFindStudentReviews(candidates, question, mode);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("keywords", pq.displayKeywords);
        result.put("budgetText", pq.budgetText);
        result.put("colleges", candidates);
        result.put("studentReviews", studentReviews);

        if (useCloudMode(oidcHeader)) {
            String instant = instantFriendlyReply(question);
            if (instant != null) {
                result.put("answer", instant);
                result.put("llmUsed", false);
                result.put("pdfCitations", List.of());
                return ResponseEntity.ok(result);
            }

            for (CloudProvider provider : resolveCloudProviders(oidcHeader)) {
                try {
                    String payload = buildCloudChatPayloadJson(provider.model(), question, mode, pq.budgetText, candidates, studentReviews, body, false);
                    HttpRequest req = HttpRequest.newBuilder()
                            .uri(URI.create(provider.baseUrl() + "/chat/completions"))
                            .header("Content-Type", "application/json")
                            .header("Authorization", "Bearer " + provider.token())
                            .timeout(Duration.ofSeconds(60))
                            .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                            .build();
                    HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        String content = extractMessageContent(resp.body());
                        if (content != null && !content.isBlank()) {
                            String cleaned = content.replaceAll("(?is)<think>.*?</think>", "").trim();
                            lastCloudError.set(null);
                            result.put("answer", cleaned);
                            result.put("llmUsed", true);
                            result.put("engine", provider.name());
                            result.put("model", provider.model());
                            result.put("pdfCitations", List.of());
                            return ResponseEntity.ok(result);
                        }
                    } else {
                        String snippet = resp.body() == null ? "" : resp.body().substring(0, Math.min(200, resp.body().length()));
                        lastCloudError.set(new LastError(provider.name(), resp.statusCode(), snippet, System.currentTimeMillis()));
                        System.err.println("[Yumiko] /ask " + provider.name() + " HTTP " + resp.statusCode() + ": " + snippet);
                    }
                } catch (Exception ex) {
                    System.err.println("[Yumiko] /ask " + provider.name() + " error: " + ex.getClass().getSimpleName());
                }
            }

            result.put("answer", smartYumikoFallback(question, pq.budgetText, candidates));
            result.put("llmUsed", false);
            result.put("engine", "smart-fallback");
            result.put("pdfCitations", List.of());
            return ResponseEntity.ok(result);
        }

        Map<String, Object> aiPayload = new LinkedHashMap<>();
        aiPayload.put("question", question);
        aiPayload.put("mode", mode);
        aiPayload.put("budgetText", pq.budgetText);
        aiPayload.put("keywords", pq.displayKeywords);
        aiPayload.put("candidates", candidates);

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
            result.put("answer", smartYumikoFallback(question, pq.budgetText, candidates));
            result.put("llmUsed", false);
            result.put("pdfCitations", List.of());
            return ResponseEntity.ok(result);
        }
    }

    private String instantFriendlyReply(String question) {
        String q = (question == null ? "" : question).trim().toLowerCase(Locale.ROOT).replaceAll("[!?.,]+", "");
        if (GREETING_HI.matcher(q).matches()) {
            return "Hey! I'm Yumiko, your UniLens college buddy. Just finished 12th and figuring out where to study? Tell me your city, course (like B.Tech, BCA, or Nursing), or budget and I'll help you shortlist real colleges!";
        }
        if (GREETING_WHO.matcher(q).find()) {
            return "I'm Yumiko — your friendly UniLens guide for finding the right college after 12th! I pull real verified colleges and universities straight from our Neo4j AISHE graph.";
        }
        if (GREETING_HOW.matcher(q).find()) {
            return "Doing great and ready to help you explore colleges! Which city or course are you thinking about?";
        }
        if (GREETING_THX.matcher(q).matches()) {
            return "Anytime! Ask me whenever you want to compare campuses or explore another city.";
        }
        if (GREETING_BYE.matcher(q).matches()) {
            return "See you around! Best of luck with your college journey.";
        }
        return null;
    }

    /**
     * Warm, data-grounded 24/7 fallback response when cloud LLM credits/keys aren't active yet
     * or a provider is briefly down — never leaves students with a broken error string.
     */
    private String smartYumikoFallback(String question, String budgetText, List<Map<String, Object>> candidates) {
        if (candidates != null && !candidates.isEmpty()) {
            StringBuilder sb = new StringBuilder("Here are ")
                    .append(candidates.size())
                    .append(" verified option")
                    .append(candidates.size() == 1 ? "" : "s")
                    .append(" from the official AISHE directory:\n");
            int show = Math.min(4, candidates.size());
            for (int i = 0; i < show; i++) {
                Map<String, Object> c = candidates.get(i);
                String loc = formatLocation(c);
                String mgmt = String.valueOf(c.getOrDefault("management", "")).trim();
                sb.append("\n").append(i + 1).append(". **").append(c.getOrDefault("name", "Institution")).append("** — ").append(loc);
                if (!mgmt.isEmpty()) sb.append(" (").append(mgmt).append(")");
            }
            if (budgetText != null && !budgetText.isBlank()) {
                sb.append("\n\nAISHE doesn't store exact tuition fees, so double-check your ").append(budgetText).append(" budget directly on each official college website.");
            } else {
                sb.append("\n\nTap any card below to check directions, affiliations, and student reviews!");
            }
            return sb.toString();
        }

        String q = (question == null ? "" : question).toLowerCase(Locale.ROOT);
        if (q.contains("tip") || q.contains("choose") || q.contains("pick") || q.contains("compare") || q.contains("after 12th")) {
            return "Here's a quick checklist for picking a college after 12th:\n\n" +
                    "1. **Check official accreditation & affiliation** — verify the college is listed in AISHE and check its affiliating university right on its UniLens profile.\n" +
                    "2. **Compare fees, location & real student reviews** — use the **Compare** page and **Student Reviews** tab to hear from current students and alumni (especially in your exact course) before deciding.\n" +
                    "3. **Tell me your city & course** (like \"B.Tech in Chandigarh\" or \"CGC Jhanjeri\") and I'll pull real options for you!";
        }
        if (q.contains("fee") || q.contains("budget") || q.contains("cost") || q.contains("lakh")) {
            return "AISHE directory records don't list live tuition fees, so always confirm exact semester fees and hostel costs on the official college site. Generally, government colleges are much lighter on the pocket than private un-aided campuses — tell me a city and course (e.g., \"government engineering in Punjab\") and I'll shortlist matches!";
        }
        if (q.contains("cgc") || q.contains("lpu") || q.contains("cu ") || q.contains("chandigarh university")) {
            return "Try searching directly in the **Explore** directory for `cgc jhanjeri`, `cgc university`, `lpu`, or `chandigarh university` — all official AISHE records are indexed there! You can also ask me with a city and course like \"B.Tech in Mohali\".";
        }
        return "I'm Yumiko! Tell me a **city, course, or college name** (for example: \"B.Tech colleges in Chandigarh\", \"CGC Jhanjeri\", or \"government nursing in Punjab\") and I'll pull verified AISHE matches for you right away.";
    }

    private Map<String, Object> extractPdfStateless(String filename, byte[] bytes) throws IOException {
        String docId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        List<Map<String, Object>> chunks = new ArrayList<>();
        int pagesCount;
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            pagesCount = doc.getNumberOfPages();
            int maxPages = Math.min(pagesCount, 60);
            PDFTextStripper stripper = new PDFTextStripper();
            for (int p = 1; p <= maxPages; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String raw = stripper.getText(doc);
                for (String piece : chunkText(raw, 850, 140)) {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("id", docId + "-" + p + "-" + chunks.size());
                    c.put("docId", docId);
                    c.put("filename", filename);
                    c.put("page", p);
                    c.put("text", piece);
                    chunks.add(c);
                    if (chunks.size() >= 250) break;
                }
                if (chunks.size() >= 250) break;
            }
        }

        Map<String, Object> docMeta = new LinkedHashMap<>();
        docMeta.put("docId", docId);
        docMeta.put("filename", filename);
        docMeta.put("pages", pagesCount);
        docMeta.put("chunks", chunks.size());
        docMeta.put("sizeBytes", bytes.length);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cloudStateless", true);
        out.put("document", docMeta);
        out.put("extractedChunks", chunks);
        if (chunks.isEmpty()) {
            out.put("warning", "No selectable text found in \"" + filename + "\" (it may be a scanned image PDF).");
        }
        return out;
    }

    private List<String> chunkText(String raw, int size, int overlap) {
        if (raw == null) return List.of();
        String cleaned = raw.replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        if (cleaned.isEmpty()) return List.of();
        if (cleaned.length() <= size) return List.of(cleaned);
        List<String> out = new ArrayList<>();
        int start = 0;
        while (start < cleaned.length()) {
            int end = Math.min(cleaned.length(), start + size);
            if (end < cleaned.length()) {
                int ws = cleaned.lastIndexOf(' ', end);
                if (ws > start + (int) (size * 0.65)) end = ws;
            }
            String piece = cleaned.substring(start, end).trim();
            if (!piece.isEmpty()) out.add(piece);
            if (end >= cleaned.length()) break;
            start = Math.max(start + 1, end - overlap);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractPdfContext(Map<String, Object> body) {
        if (body == null) return List.of();
        Object raw = body.get("pdfContext");
        if (!(raw instanceof List<?> list)) return List.of();
        List<Map<String, Object>> clean = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                Object text = m.get("text");
                if (text != null && !String.valueOf(text).isBlank()) {
                    clean.add((Map<String, Object>) m);
                }
            }
            if (clean.size() >= 4) break;
        }
        return clean;
    }

    private List<Map<String, Object>> buildPdfCitations(List<Map<String, Object>> pdfCtx) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> ch : pdfCtx) {
            String txt = String.valueOf(ch.getOrDefault("text", "")).replaceAll("\\s+", " ").trim();
            String snippet = txt.length() > 220 ? txt.substring(0, 220) + "..." : txt;
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("docId", ch.getOrDefault("docId", ""));
            c.put("filename", ch.getOrDefault("filename", "brochure.pdf"));
            c.put("page", ch.getOrDefault("page", 1));
            c.put("snippet", snippet);
            out.add(c);
        }
        return out;
    }

    /**
     * Fetches public-safe student reviews (name only, NEVER email!) matching the top colleges
     * or general review queries so Yumiko fuses real student experiences with AISHE + PDFs.
     * Gracefully returns empty list if Neo4j is temporarily unreachable.
     */
    private List<Map<String, Object>> safeFindStudentReviews(
            List<Map<String, Object>> colleges, String question, String mode) {
        if ("pdf".equalsIgnoreCase(mode)) return List.of();
        try {
            List<Map<String, Object>> collected = new ArrayList<>();
            Set<String> seenIds = new HashSet<>();

            if (colleges != null && !colleges.isEmpty()) {
                int checkColleges = Math.min(4, colleges.size());
                for (int i = 0; i < checkColleges && collected.size() < 5; i++) {
                    Object codeObj = colleges.get(i).get("aisheCode");
                    if (codeObj == null) continue;
                    List<Map<String, Object>> forCol = reviewService.getPublicReviews(
                            codeObj.toString(), null, null, null, "agreed", null
                    );
                    for (int j = 0; j < Math.min(2, forCol.size()) && collected.size() < 5; j++) {
                        Map<String, Object> rev = forCol.get(j);
                        String id = String.valueOf(rev.getOrDefault("id", ""));
                        if (id.isEmpty() || seenIds.add(id)) {
                            collected.add(rev);
                        }
                    }
                }
            }

            if (collected.isEmpty() && question != null) {
                String ql = question.toLowerCase(Locale.ROOT);
                if (ql.contains("review") || ql.contains("feedback") || ql.contains("experience")
                        || ql.contains("rating") || ql.contains("student")) {
                    List<Map<String, Object>> all = reviewService.getPublicReviews(
                            null, null, null, null, "agreed", null
                    );
                    for (int i = 0; i < Math.min(4, all.size()); i++) {
                        collected.add(all.get(i));
                    }
                }
            }
            return collected;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String strClean(Object o, int max) {
        if (o == null) return "";
        String s = String.valueOf(o).replaceAll("\\s+", " ").trim();
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }

    private String formatLocation(Map<String, Object> c) {
        String dist = c.get("district") == null ? "" : String.valueOf(c.get("district")).trim();
        String state = c.get("state") == null ? "" : String.valueOf(c.get("state")).trim();
        if (!dist.isEmpty() && !state.isEmpty()) return dist + ", " + state;
        return !dist.isEmpty() ? dist : (!state.isEmpty() ? state : "India");
    }

    private String readTruncated(InputStream is, int maxBytes) {
        if (is == null) return "";
        try {
            byte[] data = is.readNBytes(maxBytes);
            return new String(data, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
        } catch (Exception e) {
            return "";
        }
    }

    private void writeSseDelta(java.io.OutputStream os, String delta, boolean done) throws IOException {
        String frame = "data: {\"delta\":" + jStr(delta) + ",\"done\":" + done + "}\n\n";
        os.write(frame.getBytes(StandardCharsets.UTF_8));
        os.flush();
    }

    private String buildCloudChatPayloadJson(
            String model,
            String question,
            String mode,
            String budgetText,
            List<Map<String, Object>> candidates,
            List<Map<String, Object>> studentReviews,
            Map<String, Object> body,
            boolean stream) {
        List<Map<String, Object>> pdfCtx = extractPdfContext(body);
        String sys =
                "You are Yumiko, a warm, friendly AI college buddy in UniLens for Indian students.\n" +
                "- Combine ALL THREE sources when available: (1) Official AISHE VERIFIED MATCHES, (2) real public STUDENT REVIEWS, and (3) uploaded PDF EXCERPTS.\n" +
                "- Only mention colleges listed in VERIFIED MATCHES or STUDENT REVIEWS. Do not invent names, fees, rankings, or reviews.\n" +
                "- Copy each college's Government/Private status strictly as listed; for any University without a listed Government/Private label, NEVER call it private or government.\n" +
                "- If STUDENT REVIEWS are provided, highlight what real students/alumni said (course, overall score, strengths/concerns, agree stars — reviewer first/display name only, never emails). If none are provided, be honest that no student reviews are posted yet.\n" +
                "- Never claim a college is within budget — remind students to verify current fees on official sites.\n" +
                "- Keep it warm, friendly, and concise (3-5 sentences).\n" +
                (pdfCtx.isEmpty()
                        ? "- No PDF is attached, so never write page citations or brackets."
                        : "- Answer using PDF EXCERPTS when relevant, citing the exact [filename, p.X] shown.");

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", sys));

        Object hist = body == null ? null : body.get("history");
        if (hist instanceof List<?> list) {
            int start = Math.max(0, list.size() - 6);
            for (int i = start; i < list.size(); i++) {
                Object item = list.get(i);
                if (item instanceof Map<?, ?> m) {
                    String role = String.valueOf(m.get("role"));
                    String content = m.get("content") == null ? "" : String.valueOf(m.get("content")).trim();
                    if (("user".equals(role) || "assistant".equals(role)) && !content.isEmpty()) {
                        messages.add(Map.of("role", role, "content", content.length() > 360 ? content.substring(0, 360) : content));
                    }
                }
            }
        }

        StringBuilder userMsg = new StringBuilder("Student: ").append(question);
        if (budgetText != null && !budgetText.isBlank()) {
            userMsg.append("\n\nUSER BUDGET: ").append(budgetText)
                    .append(" (NOTE: AISHE database does NOT store tuition fees.)");
        }
        if (!"pdf".equalsIgnoreCase(mode) && candidates != null && !candidates.isEmpty()) {
            userMsg.append("\n\nVERIFIED MATCHES (from Neo4j):");
            int max = Math.min(5, candidates.size());
            for (int i = 0; i < max; i++) {
                Map<String, Object> c = candidates.get(i);
                String mgmt = c.get("management") == null ? "" : String.valueOf(c.get("management")).trim();
                if (mgmt.isEmpty()) {
                    mgmt = "University".equals(String.valueOf(c.get("nodeType")))
                            ? "University (type not listed — do NOT label private or government)"
                            : "Type not listed — check official site";
                }
                userMsg.append("\n").append(i + 1).append(". ")
                        .append(c.getOrDefault("name", "Unknown"))
                        .append(" (").append(c.getOrDefault("aisheCode", "")).append(") | ")
                        .append(formatLocation(c)).append(" | ").append(mgmt);
            }
        }
        if (studentReviews != null && !studentReviews.isEmpty()) {
            userMsg.append("\n\nSTUDENT REVIEWS (real public UniLens submissions — display name only, never emails):");
            for (int i = 0; i < studentReviews.size(); i++) {
                Map<String, Object> r = studentReviews.get(i);
                String status = "ALUMNI".equals(String.valueOf(r.get("enrollmentStatus"))) ? "Passed Out" : "Currently Studying";
                String practical = strClean(r.get("practicalRealitySummary"), 220);
                String strengths = strClean(r.get("strengthsComplaints"), 220);
                userMsg.append("\n").append(i + 1).append(". ")
                        .append(r.getOrDefault("collegeName", "College"))
                        .append(" (").append(r.getOrDefault("collegeAisheCode", "")).append(") — ")
                        .append(r.getOrDefault("reviewerName", "Student")).append(", ")
                        .append(r.getOrDefault("courseName", "Course")).append(" (").append(status).append(") | ")
                        .append("Overall ").append(r.getOrDefault("overallRating", "?")).append("/5, ")
                        .append("Placements ").append(r.getOrDefault("placementScore", "?")).append(", ")
                        .append("Labs ").append(r.getOrDefault("labsScore", "?")).append(", ")
                        .append("Faculty ").append(r.getOrDefault("facultyScore", "?")).append(", ")
                        .append("Agree stars: ").append(r.getOrDefault("agreeCount", 0));
                if (!practical.isEmpty()) userMsg.append(" | Reality: ").append(practical);
                if (!strengths.isEmpty()) userMsg.append(" | Notes: ").append(strengths);
            }
        }
        if (!pdfCtx.isEmpty()) {
            userMsg.append("\n\nPDF EXCERPTS (from student's uploaded brochure):");
            int maxPdf = Math.min(4, pdfCtx.size());
            for (int i = 0; i < maxPdf; i++) {
                Map<String, Object> ch = pdfCtx.get(i);
                String fn = String.valueOf(ch.getOrDefault("filename", "brochure.pdf"));
                String pg = String.valueOf(ch.getOrDefault("page", 1));
                String tx = String.valueOf(ch.getOrDefault("text", "")).replaceAll("\\s+", " ").trim();
                if (tx.length() > 700) tx = tx.substring(0, 700);
                userMsg.append("\n[").append(fn).append(", p.").append(pg).append("] ").append(tx);
            }
        }
        if (model.toLowerCase(Locale.ROOT).contains("qwen")) {
            userMsg.append("\n\nReply warmly as Yumiko. /no_think");
        } else {
            userMsg.append("\n\nReply warmly as Yumiko.");
        }
        messages.add(Map.of("role", "user", "content", userMsg.toString()));

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("model", model);
        req.put("stream", stream);
        req.put("temperature", 0.4);
        req.put("max_tokens", 360);
        req.put("messages", messages);
        return toJson(req);
    }

    private record ThinkResult(String emit, String carry, boolean inThink) {}

    private static ThinkResult filterThinkChunk(String text, boolean inThink, boolean flush) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            if (inThink) {
                int end = indexOfIgnoreCase(text, "</think>", i);
                if (end == -1) {
                    return new ThinkResult(out.toString(), "", true);
                }
                i = end + 8;
                inThink = false;
            } else {
                int start = indexOfIgnoreCase(text, "<think>", i);
                if (start == -1) {
                    if (!flush && text.length() - i < 8) {
                        int lt = text.lastIndexOf('<');
                        if (lt >= i) {
                            out.append(text, i, lt);
                            return new ThinkResult(out.toString(), text.substring(lt), false);
                        }
                    }
                    out.append(text, i, text.length());
                    return new ThinkResult(out.toString(), "", false);
                }
                out.append(text, i, start);
                i = start + 7;
                inThink = true;
            }
        }
        return new ThinkResult(out.toString(), "", inThink);
    }

    private static int indexOfIgnoreCase(String haystack, String needle, int from) {
        return haystack.toLowerCase(Locale.ROOT).indexOf(needle.toLowerCase(Locale.ROOT), from);
    }

    private static String extractDeltaContent(String json) {
        int deltaIdx = json.indexOf("\"delta\"");
        if (deltaIdx == -1) return null;
        return extractStringField(json, "content", deltaIdx);
    }

    private static String extractMessageContent(String json) {
        int msgIdx = json.indexOf("\"message\"");
        if (msgIdx == -1) return null;
        return extractStringField(json, "content", msgIdx);
    }

    private static String extractStringField(String json, String field, int startAt) {
        String key = "\"" + field + "\"";
        int keyIdx = json.indexOf(key, startAt);
        if (keyIdx == -1) return null;
        int colon = json.indexOf(':', keyIdx + key.length());
        if (colon == -1) return null;
        int p = colon + 1;
        while (p < json.length() && Character.isWhitespace(json.charAt(p))) p++;
        if (p >= json.length() || json.charAt(p) != '"') return null;
        p++;
        StringBuilder sb = new StringBuilder();
        while (p < json.length()) {
            char c = json.charAt(p++);
            if (c == '"') return sb.toString();
            if (c == '\\' && p < json.length()) {
                char esc = json.charAt(p++);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (p + 4 <= json.length()) {
                            String hex = json.substring(p, p + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException ignored) {
                                // ignore invalid escape
                            }
                            p += 4;
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String buildLocalStreamPayloadJson(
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
