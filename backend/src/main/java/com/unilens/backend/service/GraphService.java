package com.unilens.backend.service;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GraphService {

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "have", "what",
            "which", "where", "when", "who", "whom", "best", "good", "top", "near",
            "want", "need", "looking", "find", "show", "give", "tell", "about",
            "list", "some", "any", "college", "colleges", "institute", "institutes",
            "university", "universities", "like", "very", "please", "help", "can",
            "you", "are", "how", "many", "does", "will", "would", "could", "should",
            "into", "more", "than", "also", "only", "real", "data", "info",
            "details", "according", "pdf", "aishe", "report", "explain", "suggest",
            "recommend", "under", "below", "less", "around", "within", "above",
            "budget", "fee", "fees", "cost", "tuition", "hostel", "package",
            "salary", "lakh", "lakhs", "lac", "lacs", "crore", "rupees", "inr",
            "year", "years", "total", "per", "course", "courses", "program",
            "degree", "bachelor", "master", "admission", "admissions", "hey",
            "hello", "hii", "hi", "yumiko", "name", "thanks", "thank", "nice",
            "cool", "great", "okay", "ok", "yes", "nope", "not", "normal",
            "normally", "other", "state", "states", "city", "cities", "campus",
            "train", "training", "before", "asking", "ask", "say", "talk",
            "chat", "friend", "friendly", "cute", "bot", "model"
    );

    private static final Pattern BUDGET_PATTERN = Pattern.compile(
            "(?i)(?:under|below|within|around|less\\s+than|upto|up\\s+to|budget\\s+of?)?\\s*(\\d+(?:\\.\\d+)?)\\s*(lakh|lakhs|lac|lacs|cr|crore|crores|k|rs|inr)\\b"
    );

    private static final Pattern GREETING_PATTERN = Pattern.compile(
            "(?i)^\\s*(hi+|hey+|hello+|heyy+|yo+|sup+|namaste|good\\s+(morning|afternoon|evening)|how\\s+are\\s+you|who\\s+are\\s+you|what\\s+is\\s+your\\s+name|what\\s+can\\s+you\\s+do|thanks?|thank\\s+you|bye+|see\\s+ya|do\\s+i\\s+(have|need)\\s+to\\s+train|are\\s+you\\s+(real|ai|yumiko))[!?.,\\s]*(yumiko)?[!?.,\\s]*$"
    );

    private static final Map<String, List<String>> STREAM_SYNONYMS = createStreamMap();

    private static final Map<String, List<String>> LOCATION_ALIASES = createLocationMap();

    private final Neo4jClient neo4jClient;
    private final AisheCatalogService aisheCatalog;

    public GraphService(Neo4jClient neo4jClient, AisheCatalogService aisheCatalog) {
        this.neo4jClient = neo4jClient;
        this.aisheCatalog = aisheCatalog;
    }

    private static Map<String, List<String>> createStreamMap() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        List<String> eng = List.of("engineering", "technology");
        for (String k : List.of("btech", "b-tech", "b.tech", "be", "b.e", "cse", "ece", "eee", "civil", "mechanical", "engineering", "technology", "tech", "coding", "software")) {
            m.put(k, eng);
        }
        for (String k : List.of("bca", "mca", "computer")) {
            m.put(k, List.of("computer", "technology", "information"));
        }
        for (String k : List.of("mba", "bba", "management", "business")) {
            m.put(k, List.of("management", "business", "commerce"));
        }
        for (String k : List.of("mbbs", "medical", "medicine", "doctor", "neet")) {
            m.put(k, List.of("medical", "health"));
        }
        m.put("nursing", List.of("nursing"));
        for (String k : List.of("pharmacy", "bpharm", "b.pharm", "pharma")) {
            m.put(k, List.of("pharmacy", "pharmaceutical"));
        }
        for (String k : List.of("law", "llb", "legal")) {
            m.put(k, List.of("law", "legal"));
        }
        for (String k : List.of("architecture", "barch", "b.arch")) {
            m.put(k, List.of("architecture"));
        }
        for (String k : List.of("dental", "bds")) {
            m.put(k, List.of("dental"));
        }
        for (String k : List.of("design", "fashion", "nift")) {
            m.put(k, List.of("design", "fashion"));
        }
        for (String k : List.of("commerce", "bcom", "b.com", "mcom")) {
            m.put(k, List.of("commerce"));
        }
        for (String k : List.of("science", "bsc", "b.sc", "msc")) {
            m.put(k, List.of("science"));
        }
        for (String k : List.of("arts", "humanities", "ba", "b.a")) {
            m.put(k, List.of("arts"));
        }
        for (String k : List.of("hotel", "hospitality")) {
            m.put(k, List.of("hotel", "hospitality"));
        }
        for (String k : List.of("education", "bed", "b.ed")) {
            m.put(k, List.of("education"));
        }
        for (String k : List.of("agriculture", "agri")) {
            m.put(k, List.of("agriculture"));
        }
        return m;
    }

    private static Map<String, List<String>> createLocationMap() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("chandigarh", List.of("chandigarh"));
        m.put("mohali", List.of("s.a.s nagar", "mohali"));
        m.put("panchkula", List.of("panchkula"));
        m.put("landran", List.of("landran"));
        m.put("jhanjeri", List.of("jhanjeri"));
        m.put("kharar", List.of("kharar"));
        m.put("rajpura", List.of("rajpura"));
        m.put("patiala", List.of("patiala"));
        m.put("ludhiana", List.of("ludhiana"));
        m.put("jalandhar", List.of("jalandhar"));
        m.put("amritsar", List.of("amritsar"));
        m.put("phagwara", List.of("phagwara", "kapurthala"));
        m.put("punjab", List.of("punjab"));
        m.put("delhi", List.of("delhi", "new delhi"));
        m.put("noida", List.of("noida", "gautam buddha nagar"));
        m.put("gurgaon", List.of("gurgaon", "gurugram"));
        m.put("gurugram", List.of("gurugram", "gurgaon"));
        m.put("haryana", List.of("haryana"));
        m.put("himachal", List.of("himachal pradesh"));
        m.put("shimla", List.of("shimla"));
        m.put("solan", List.of("solan"));
        m.put("uttarakhand", List.of("uttarakhand"));
        m.put("dehradun", List.of("dehradun"));
        m.put("jaipur", List.of("jaipur"));
        m.put("rajasthan", List.of("rajasthan"));
        m.put("lucknow", List.of("lucknow"));
        m.put("kanpur", List.of("kanpur"));
        m.put("uttar pradesh", List.of("uttar pradesh"));
        m.put("mumbai", List.of("mumbai"));
        m.put("pune", List.of("pune"));
        m.put("maharashtra", List.of("maharashtra"));
        m.put("bangalore", List.of("bengaluru", "bangalore"));
        m.put("bengaluru", List.of("bengaluru", "bangalore"));
        m.put("karnataka", List.of("karnataka"));
        m.put("hyderabad", List.of("hyderabad"));
        m.put("telangana", List.of("telangana"));
        m.put("chennai", List.of("chennai"));
        m.put("tamil nadu", List.of("tamil nadu"));
        m.put("kolkata", List.of("kolkata"));
        m.put("west bengal", List.of("west bengal"));
        m.put("ahmedabad", List.of("ahmedabad"));
        m.put("gujarat", List.of("gujarat"));
        m.put("bhopal", List.of("bhopal"));
        m.put("indore", List.of("indore"));
        m.put("madhya pradesh", List.of("madhya pradesh"));
        m.put("kerala", List.of("kerala"));
        m.put("kochi", List.of("ernakulam", "kochi"));
        m.put("bihar", List.of("bihar"));
        m.put("patna", List.of("patna"));
        m.put("odisha", List.of("odisha"));
        m.put("bhubaneswar", List.of("khordha", "bhubaneswar"));
        m.put("goa", List.of("goa"));
        m.put("assam", List.of("assam"));
        m.put("guwahati", List.of("kamrup", "guwahati"));
        m.put("jammu", List.of("jammu"));
        m.put("kashmir", List.of("srinagar", "jammu and kashmir"));
        m.put("jharkhand", List.of("jharkhand"));
        m.put("chhattisgarh", List.of("chhattisgarh"));
        m.put("andhra pradesh", List.of("andhra pradesh"));
        return m;
    }

    public static class ParsedQuery {
        public boolean isGreeting;
        public String budgetText;
        public List<String> locations = new ArrayList<>();
        public List<String> streamTerms = new ArrayList<>();
        public String managementFilter; // "government" or "private" or null
        public List<String> customKeywords = new ArrayList<>();
        public List<String> displayKeywords = new ArrayList<>();
        public boolean hasCollegeIntent;
        public boolean wantsCgcGroup;
        public boolean wantsJhanjeri;
        public boolean wantsLandran;
    }

    public ParsedQuery parseQuery(String rawPrompt) {
        ParsedQuery pq = new ParsedQuery();
        if (rawPrompt == null || rawPrompt.isBlank()) {
            pq.isGreeting = true;
            return pq;
        }
        String trimmed = rawPrompt.trim();
        if (GREETING_PATTERN.matcher(trimmed).matches()) {
            pq.isGreeting = true;
            return pq;
        }

        String lower = trimmed.toLowerCase(Locale.ROOT);

        // Extract budget mention (e.g. "7lakh", "under 5 lakhs", "2 lakh") and remove before keyword matching
        Matcher bm = BUDGET_PATTERN.matcher(lower);
        if (bm.find()) {
            pq.budgetText = bm.group(1) + " " + bm.group(2);
            lower = bm.replaceAll(" ");
        }

        // Normalize common degrees with punctuation
        lower = lower.replace("b.tech", "btech")
                .replace("b tech", "btech")
                .replace("b.e.", "be")
                .replace("m.tech", "mtech")
                .replace("b.sc", "bsc")
                .replace("b.com", "bcom")
                .replace("b.ed", "bed")
                .replace("b.pharm", "bpharm")
                .replace("b.arch", "barch")
                .replace("ba llb", "llb");

        // Detect CGC group brand queries (so "chandigarh group of colleges" doesn't turn into generic Chandigarh UT!)
        if (lower.contains("chandigarh group of colleges") || lower.contains("chandigarh group")
                || Pattern.compile("\\bcgc\\b").matcher(lower).find()) {
            pq.wantsCgcGroup = true;
            pq.displayKeywords.add("cgc");
            lower = lower.replace("chandigarh group of colleges", " ")
                    .replace("chandigarh group", " ")
                    .replaceAll("\\bcgc\\b", " ");
        }
        if (Pattern.compile("\\bjhanjeri\\b").matcher(lower).find()) {
            pq.wantsJhanjeri = true;
            if (!pq.displayKeywords.contains("jhanjeri")) pq.displayKeywords.add("jhanjeri");
        }
        if (Pattern.compile("\\blandran\\b").matcher(lower).find()) {
            pq.wantsLandran = true;
            if (!pq.displayKeywords.contains("landran")) pq.displayKeywords.add("landran");
        }

        // Multi-word locations first
        LinkedHashSet<String> locs = new LinkedHashSet<>();
        for (String multi : List.of("uttar pradesh", "madhya pradesh", "himachal pradesh", "tamil nadu", "west bengal", "andhra pradesh", "new delhi")) {
            if (lower.contains(multi)) {
                locs.addAll(LOCATION_ALIASES.getOrDefault(multi, List.of(multi)));
                pq.displayKeywords.add(multi);
                lower = lower.replace(multi, " ");
            }
        }

        // Management intent
        if (Pattern.compile("\\b(government|govt|public|state govt|central govt)\\b").matcher(lower).find()) {
            pq.managementFilter = "government";
            pq.displayKeywords.add("government");
            lower = lower.replaceAll("\\b(government|govt|public)\\b", " ");
        } else if (Pattern.compile("\\b(private|pvt)\\b").matcher(lower).find()) {
            pq.managementFilter = "private";
            pq.displayKeywords.add("private");
            lower = lower.replaceAll("\\b(private|pvt)\\b", " ");
        }

        String cleaned = lower.replaceAll("[^a-z0-9\\s-]", " ").trim();
        LinkedHashSet<String> streamSet = new LinkedHashSet<>();
        LinkedHashSet<String> customSet = new LinkedHashSet<>();

        for (String tok : cleaned.split("\\s+")) {
            if (tok.isBlank() || tok.matches("\\d+")) continue;
            if (LOCATION_ALIASES.containsKey(tok)) {
                locs.addAll(LOCATION_ALIASES.get(tok));
                if (!pq.displayKeywords.contains(tok)) pq.displayKeywords.add(tok);
                continue;
            }
            if (STREAM_SYNONYMS.containsKey(tok)) {
                streamSet.addAll(STREAM_SYNONYMS.get(tok));
                if (!pq.displayKeywords.contains(tok)) pq.displayKeywords.add(tok);
                continue;
            }
            if (tok.length() >= 3 && !STOP_WORDS.contains(tok)) {
                customSet.add(tok);
                if (!pq.displayKeywords.contains(tok)) pq.displayKeywords.add(tok);
            }
        }

        pq.locations = new ArrayList<>(locs);
        pq.streamTerms = new ArrayList<>(streamSet);
        pq.customKeywords = new ArrayList<>(customSet);
        if (pq.customKeywords.size() > 5) {
            pq.customKeywords = pq.customKeywords.subList(0, 5);
        }

        pq.hasCollegeIntent = pq.wantsCgcGroup
                || !pq.locations.isEmpty()
                || !pq.streamTerms.isEmpty()
                || pq.managementFilter != null
                || !pq.customKeywords.isEmpty()
                || Pattern.compile("\\b(college|colleges|university|universities|institute|campus)\\b").matcher(trimmed.toLowerCase(Locale.ROOT)).find();

        return pq;
    }

    public Map<String, Object> getOverview() {
        try {
            Long colleges = neo4jClient.query("MATCH (c:College) RETURN count(c) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            Long universities = neo4jClient.query("MATCH (u:University) RETURN count(u) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            if (colleges + universities == 0) {
                return aisheCatalog.getOverview();
            }
            Long affiliations = neo4jClient.query("MATCH ()-[r:AFFILIATED_WITH]->() RETURN count(r) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            Long evidence = neo4jClient.query("MATCH (e:RatingEvidence) RETURN count(e) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            Long approvedEvidence = neo4jClient.query(
                            "MATCH (e:RatingEvidence) WHERE e.status = 'APPROVED' RETURN count(e) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);

            List<Map<String, Object>> topStates = new ArrayList<>(neo4jClient.query(
                            "MATCH (c:College) WHERE c.state IS NOT NULL AND c.state <> '' " +
                            "RETURN c.state AS state, count(c) AS count ORDER BY count DESC LIMIT 8")
                    .fetch().all());

            Map<String, Object> overview = new LinkedHashMap<>();
            overview.put("colleges", colleges);
            overview.put("universities", universities);
            overview.put("affiliations", affiliations);
            overview.put("evidenceTotal", evidence);
            overview.put("evidenceApproved", approvedEvidence);
            overview.put("topStates", topStates);
            overview.put("source", "neo4j");
            return overview;
        } catch (Exception ex) {
            return aisheCatalog.getOverview();
        }
    }

    public Optional<Map<String, Object>> getCollegeGraph(String aisheCode) {
        if (aisheCode == null || aisheCode.isBlank()) {
            return Optional.empty();
        }
        try {
            Optional<Map<String, Object>> g = getCollegeGraphNeo4j(aisheCode);
            return g.isPresent() ? g : aisheCatalog.getCollegeGraph(aisheCode);
        } catch (Exception ex) {
            return aisheCatalog.getCollegeGraph(aisheCode);
        }
    }

    private Optional<Map<String, Object>> getCollegeGraphNeo4j(String aisheCode) {
        String code = aisheCode.trim();

        Optional<Map<String, Object>> centerOpt = neo4jClient.query(
                        "MATCH (c:College {aishe_code: $code}) " +
                        "RETURN c.aishe_code AS aisheCode, c.name AS name, c.state AS state, " +
                        "c.district AS district, c.college_type AS collegeType, c.management AS management, " +
                        "c.established_year AS establishedYear, c.university_aishe_code AS universityAisheCode, " +
                        "c.university_name AS universityName")
                .bind(code).to("code")
                .fetch().one();

        if (centerOpt.isEmpty()) {
            // Also support direct :University profiles (e.g. Lovely Professional University, Chandigarh University, Thapar)
            Optional<Map<String, Object>> uniCenter = neo4jClient.query(
                            "MATCH (u:University {aishe_code: $code}) " +
                            "OPTIONAL MATCH (allC:College)-[:AFFILIATED_WITH]->(u) " +
                            "RETURN u.aishe_code AS aisheCode, u.name AS name, u.state AS state, " +
                            "u.district AS district, u.established_year AS establishedYear, " +
                            "u.website AS website, count(allC) AS totalAffiliated LIMIT 1")
                    .bind(code).to("code")
                    .fetch().one();
            if (uniCenter.isEmpty()) {
                return Optional.empty();
            }

            List<Map<String, Object>> affiliated = new ArrayList<>(neo4jClient.query(
                            "MATCH (p:College)-[:AFFILIATED_WITH]->(u:University {aishe_code: $code}) " +
                            "RETURN p.aishe_code AS aisheCode, p.name AS name, p.district AS district, " +
                            "p.state AS state, p.college_type AS collegeType LIMIT 12")
                    .bind(code).to("code")
                    .fetch().all());

            Long approvedCount = neo4jClient.query(
                            "MATCH (e:RatingEvidence {collegeAisheCode: $code}) WHERE e.status = 'APPROVED' RETURN count(e) AS cnt")
                    .bind(code).to("code")
                    .fetchAs(Long.class).one().orElse(0L);
            Long pendingCount = neo4jClient.query(
                            "MATCH (e:RatingEvidence {collegeAisheCode: $code}) WHERE e.status = 'PENDING' RETURN count(e) AS cnt")
                    .bind(code).to("code")
                    .fetchAs(Long.class).one().orElse(0L);

            Map<String, Object> graph = new LinkedHashMap<>();
            graph.put("center", uniCenter.get());
            graph.put("university", uniCenter.get());
            graph.put("peers", affiliated);
            graph.put("isUniversityView", true);
            graph.put("evidenceSummary", Map.of(
                    "approved", approvedCount,
                    "pending", pendingCount,
                    "total", approvedCount + pendingCount
            ));
            return Optional.of(graph);
        }

        Optional<Map<String, Object>> universityOpt = neo4jClient.query(
                        "MATCH (:College {aishe_code: $code})-[:AFFILIATED_WITH]->(u:University) " +
                        "OPTIONAL MATCH (allC:College)-[:AFFILIATED_WITH]->(u) " +
                        "RETURN u.aishe_code AS aisheCode, u.name AS name, u.state AS state, " +
                        "u.district AS district, u.established_year AS establishedYear, " +
                        "u.website AS website, count(allC) AS totalAffiliated LIMIT 1")
                .bind(code).to("code")
                .fetch().one();

        List<Map<String, Object>> peers = new ArrayList<>(neo4jClient.query(
                        "MATCH (c:College {aishe_code: $code})-[:AFFILIATED_WITH]->(u:University)<-[:AFFILIATED_WITH]-(p:College) " +
                        "WHERE p.aishe_code <> c.aishe_code " +
                        "RETURN p.aishe_code AS aisheCode, p.name AS name, p.district AS district, " +
                        "p.state AS state, p.college_type AS collegeType LIMIT 12")
                .bind(code).to("code")
                .fetch().all());

        Long approvedCount = neo4jClient.query(
                        "MATCH (e:RatingEvidence {collegeAisheCode: $code}) WHERE e.status = 'APPROVED' RETURN count(e) AS cnt")
                .bind(code).to("code")
                .fetchAs(Long.class).one().orElse(0L);

        Long pendingCount = neo4jClient.query(
                        "MATCH (e:RatingEvidence {collegeAisheCode: $code}) WHERE e.status = 'PENDING' RETURN count(e) AS cnt")
                .bind(code).to("code")
                .fetchAs(Long.class).one().orElse(0L);

        Map<String, Object> graph = new LinkedHashMap<>();
        graph.put("center", centerOpt.get());
        graph.put("university", universityOpt.orElse(null));
        graph.put("peers", peers);
        graph.put("evidenceSummary", Map.of(
                "approved", approvedCount,
                "pending", pendingCount,
                "total", approvedCount + pendingCount
        ));
        return Optional.of(graph);
    }

    public List<Map<String, Object>> findMatchingColleges(ParsedQuery pq, int limit) {
        if (pq.isGreeting || !pq.hasCollegeIntent) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 10));
        try {
            List<Map<String, Object>> neo4jHits = findMatchingCollegesNeo4j(pq, safeLimit);
            if (!neo4jHits.isEmpty()) {
                return neo4jHits;
            }
            return aisheCatalog.findMatchingColleges(pq, safeLimit);
        } catch (Exception ex) {
            return aisheCatalog.findMatchingColleges(pq, safeLimit);
        }
    }

    private List<Map<String, Object>> findMatchingCollegesNeo4j(ParsedQuery pq, int safeLimit) {

        if (pq.wantsCgcGroup) {
            String cgcCypher =
                    "MATCH (c:College) " +
                    "WITH c, toLower(coalesce(c.name,'')) AS lName, toLower(coalesce(c.website,'')) AS lWeb, " +
                    "  toLower(coalesce(c.state,'')) AS lState, toLower(coalesce(c.district,'')) AS lDist " +
                    "WHERE (lWeb CONTAINS 'cgc.ac.in' OR lWeb CONTAINS 'cgc.edu.in' OR lName =~ '(?i).*\\bcgc\\b.*' " +
                    "  OR (lState = 'punjab' AND lDist = 's.a.s nagar' AND (lName CONTAINS 'jhanjeri' OR lName CONTAINS 'landran'))) " +
                    "AND (NOT $wantsJhanjeri OR lName CONTAINS 'jhanjeri' OR lWeb CONTAINS 'cgc.ac.in') " +
                    "AND (NOT $wantsLandran OR lName CONTAINS 'landran' OR lWeb CONTAINS 'cgc.edu.in') " +
                    "AND (NOT $hasStream OR any(st IN $streams WHERE lName CONTAINS st)) " +
                    "WITH c, lName, " +
                    "  CASE WHEN $wantsJhanjeri AND lName CONTAINS 'jhanjeri' THEN 100 " +
                    "       WHEN $wantsLandran AND lName CONTAINS 'landran' THEN 100 " +
                    "       WHEN lName CONTAINS 'jhanjeri' THEN 60 " +
                    "       WHEN lName =~ '(?i).*\\bcgc\\b.*' THEN 55 ELSE 30 END AS rankScore " +
                    "RETURN c.aishe_code AS aisheCode, c.name AS name, c.state AS state, " +
                    "  c.district AS district, c.college_type AS collegeType, c.management AS management, " +
                    "  c.established_year AS establishedYear, c.location_type AS locationType, " +
                    "  c.website AS website, c.university_name AS universityName, 'College' AS nodeType, rankScore " +
                    "ORDER BY rankScore DESC, name ASC LIMIT $lim";

            Collection<Map<String, Object>> cgcRows = neo4jClient.query(cgcCypher)
                    .bind(pq.wantsJhanjeri).to("wantsJhanjeri")
                    .bind(pq.wantsLandran).to("wantsLandran")
                    .bind(!pq.streamTerms.isEmpty()).to("hasStream")
                    .bind(pq.streamTerms).to("streams")
                    .bind(safeLimit).to("lim")
                    .fetch().all();

            if (cgcRows.isEmpty() && !pq.streamTerms.isEmpty()) {
                cgcRows = neo4jClient.query(cgcCypher)
                        .bind(pq.wantsJhanjeri).to("wantsJhanjeri")
                        .bind(pq.wantsLandran).to("wantsLandran")
                        .bind(false).to("hasStream")
                        .bind(List.of()).to("streams")
                        .bind(safeLimit).to("lim")
                        .fetch().all();
            }

            return enrichWithApprovedAvg(cgcRows, pq.displayKeywords);
        }

        // Build exact regex patterns for whole-word matching so "lakh" NEVER matches "Lakhimpur"
        List<String> customRegexes = new ArrayList<>();
        for (String kw : pq.customKeywords) {
            String safe = kw.replaceAll("[^a-z0-9-]", "");
            if (!safe.isBlank()) {
                customRegexes.add("(?i).*\\b" + safe + "\\b.*");
            }
        }

        boolean hasLoc = !pq.locations.isEmpty();
        boolean hasStream = !pq.streamTerms.isEmpty();
        boolean hasMgmt = pq.managementFilter != null;
        boolean hasCustom = !customRegexes.isEmpty();

        // Special friendly boost for Chandigarh: exact Chandigarh UT comes first, then Tricity Mohali/S.A.S Nagar
        boolean wantsChandigarh = pq.locations.contains("chandigarh");
        List<String> strictStatesOrDistricts = new ArrayList<>(pq.locations);

        String cypher =
                "CALL () { " +
                "  MATCH (c:College) " +
                "  RETURN c.aishe_code AS aisheCode, c.name AS name, c.state AS state, " +
                "    c.district AS district, c.college_type AS collegeType, c.management AS management, " +
                "    c.established_year AS establishedYear, c.location_type AS locationType, " +
                "    c.website AS website, c.university_name AS universityName, 'College' AS nodeType " +
                "  UNION ALL " +
                "  MATCH (u:University) " +
                "  RETURN u.aishe_code AS aisheCode, u.name AS name, u.state AS state, " +
                "    u.district AS district, 'University' AS collegeType, '' AS management, " +
                "    u.established_year AS establishedYear, coalesce(u.location_type, '') AS locationType, " +
                "    u.website AS website, '' AS universityName, 'University' AS nodeType " +
                "} " +
                "WITH aisheCode, name, state, district, collegeType, management, establishedYear, locationType, website, universityName, nodeType, " +
                "  toLower(coalesce(name,'')) AS lName, " +
                "  toLower(coalesce(state,'')) AS lState, " +
                "  toLower(coalesce(district,'')) AS lDist, " +
                "  toLower(coalesce(management,'')) AS lMgmt, " +
                "  toLower(coalesce(universityName,'')) AS lUni, " +
                "  toLower(coalesce(website,'')) AS lWeb " +
                // HARD LOCATION FILTER (including Chandigarh tricity name check and campus localities like Jhanjeri/Landran!)
                "WHERE (NOT $hasLoc OR any(loc IN $locs WHERE lState = loc OR lDist = loc " +
                "  OR (loc IN ['jhanjeri','landran','kharar','rajpura'] AND lName CONTAINS loc) " +
                "  OR ($wantsChd AND lName CONTAINS 'chandigarh' AND lState IN ['chandigarh','punjab']))) " +
                // HARD STREAM FILTER
                "AND (NOT $hasStream OR any(st IN $streams WHERE lName CONTAINS st)) " +
                // HARD MANAGEMENT FILTER
                "AND (NOT $hasMgmt OR lMgmt CONTAINS $mgmt) " +
                // CUSTOM WHOLE-WORD KEYWORD FILTER (including CGC website domains cgc.ac.in / cgc.edu.in!)
                "AND (NOT $hasCustom OR any(rx IN $customRx WHERE lName =~ rx OR lUni =~ rx OR lWeb =~ rx)) " +
                "WITH aisheCode, name, state, district, collegeType, management, establishedYear, locationType, website, universityName, nodeType, " +
                "  CASE WHEN $wantsChd AND lState = 'chandigarh' THEN 40 ELSE 0 END AS chdExactBoost, " +
                "  CASE WHEN lMgmt CONTAINS 'government' THEN 8 ELSE 0 END AS govtBoost, " +
                "  CASE WHEN nodeType = 'University' THEN 6 ELSE 0 END AS uniBoost, " +
                "  CASE WHEN website IS NOT NULL AND trim(website) <> '' THEN 3 ELSE 0 END AS webBoost " +
                "RETURN aisheCode, name, state, district, collegeType, management, establishedYear, locationType, website, universityName, nodeType, " +
                "  (chdExactBoost + govtBoost + uniBoost + webBoost) AS rankScore " +
                "ORDER BY rankScore DESC, name ASC " +
                "LIMIT $lim";

        Collection<Map<String, Object>> rows = neo4jClient.query(cypher)
                .bind(hasLoc).to("hasLoc")
                .bind(strictStatesOrDistricts).to("locs")
                .bind(wantsChandigarh).to("wantsChd")
                .bind(hasStream).to("hasStream")
                .bind(pq.streamTerms).to("streams")
                .bind(hasMgmt).to("hasMgmt")
                .bind(pq.managementFilter == null ? "" : pq.managementFilter).to("mgmt")
                .bind(hasCustom).to("hasCustom")
                .bind(customRegexes).to("customRx")
                .bind(safeLimit).to("lim")
                .fetch().all();

        // If location + stream + custom was slightly too strict, retry without custom keywords (preserving HARD location + stream!)
        if (rows.isEmpty() && hasCustom && (hasLoc || hasStream)) {
            rows = neo4jClient.query(cypher)
                    .bind(hasLoc).to("hasLoc")
                    .bind(strictStatesOrDistricts).to("locs")
                    .bind(wantsChandigarh).to("wantsChd")
                    .bind(hasStream).to("hasStream")
                    .bind(pq.streamTerms).to("streams")
                    .bind(hasMgmt).to("hasMgmt")
                    .bind(pq.managementFilter == null ? "" : pq.managementFilter).to("mgmt")
                    .bind(false).to("hasCustom")
                    .bind(List.of()).to("customRx")
                    .bind(safeLimit).to("lim")
                    .fetch().all();
        }

        return enrichWithApprovedAvg(rows, pq.displayKeywords);
    }

    private List<Map<String, Object>> enrichWithApprovedAvg(Collection<Map<String, Object>> rows, List<String> matchedKeywords) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> clean = new LinkedHashMap<>(row);
            clean.put("matched", matchedKeywords);
            Object codeObj = clean.get("aisheCode");
            if (codeObj != null) {
                Optional<Double> avgOpt = neo4jClient.query(
                                "MATCH (e:RatingEvidence {collegeAisheCode: $code}) " +
                                "WHERE e.status = 'APPROVED' AND e.score >= 1.0 AND e.score <= 5.0 " +
                                "RETURN avg(e.score) AS avgScore")
                        .bind(codeObj.toString()).to("code")
                        .fetchAs(Double.class).one();
                clean.put("approvedAvg", avgOpt.orElse(null));
            }
            results.add(clean);
        }
        return results;
    }

    public List<String> extractKeywords(String prompt) {
        return parseQuery(prompt).displayKeywords;
    }
}
