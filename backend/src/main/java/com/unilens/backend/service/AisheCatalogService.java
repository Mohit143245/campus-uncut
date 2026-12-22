package com.unilens.backend.service;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;

/**
 * In-memory index of the official AISHE CSV datasets (49,712 colleges + 1,434 universities),
 * bundled gzipped inside resources/data/ (~2.2 MB).
 *
 * Used automatically whenever Neo4j is unreachable (e.g., AuraDB paused or auth pending)
 * or empty (0 nodes), so search, profiles, affiliation graphs, comparisons, and Yumiko AI
 * always serve real official AISHE records 24/7 with zero downtime.
 */
@Service
public class AisheCatalogService {

    private static final Map<String, String> ACRONYM_ALIASES = Map.ofEntries(
            Map.entry("lpu", "lovely professional university"),
            Map.entry("cu", "chandigarh university"),
            Map.entry("cu mohali", "chandigarh university"),
            Map.entry("pec", "punjab engineering college"),
            Map.entry("pu", "panjab university"),
            Map.entry("pu chandigarh", "panjab university"),
            Map.entry("uiet", "university institute of engineering and technology"),
            Map.entry("ccet", "chandigarh college of engineering"),
            Map.entry("tiet", "thapar institute"),
            Map.entry("du", "university of delhi"),
            Map.entry("jnu", "jawaharlal nehru university"),
            Map.entry("bhu", "banaras hindu university"),
            Map.entry("bits", "birla institute of technology and science"),
            Map.entry("vit", "vellore institute of technology"),
            Map.entry("srm", "srm institute of science and technology")
    );

    private static final Set<String> STOP_TOKENS = Set.of(
            "of", "the", "and", "in", "at", "for", "college", "colleges", "university", "group"
    );

    private static final Pattern CGC_WORD = Pattern.compile("(?i).*\\bcgc\\b.*");

    private volatile boolean loaded = false;
    private List<Map<String, Object>> colleges = List.of();
    private List<Map<String, Object>> universities = List.of();
    private List<Map<String, Object>> allInstitutions = List.of();
    private Map<String, Map<String, Object>> byCode = Map.of();
    private Map<String, List<Map<String, Object>>> affiliatedByUni = Map.of();
    private List<Map<String, Object>> topStates = List.of();
    private long affiliationCount = 0L;

    private synchronized void ensureLoaded() {
        if (loaded) return;
        long start = System.currentTimeMillis();
        List<Map<String, Object>> loadedUnis = new ArrayList<>(1500);
        List<Map<String, Object>> loadedCols = new ArrayList<>(50000);
        Map<String, Map<String, Object>> codeMap = new HashMap<>(70000);
        Map<String, List<Map<String, Object>>> affMap = new HashMap<>(2000);
        Map<String, Long> stateCounts = new HashMap<>();

        for (Map<String, String> row : readGzipCsv("/data/universities.csv.gz")) {
            String code = row.getOrDefault("aishe_code", "");
            if (code.isEmpty()) continue;
            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("aisheCode", code);
            rec.put("name", row.getOrDefault("name", ""));
            rec.put("state", row.getOrDefault("state", ""));
            rec.put("district", row.getOrDefault("district", ""));
            rec.put("website", row.getOrDefault("website", ""));
            rec.put("establishedYear", row.getOrDefault("established_year", ""));
            rec.put("locationType", row.getOrDefault("location_type", ""));
            rec.put("collegeType", "University");
            rec.put("management", "");
            rec.put("universityAisheCode", "");
            rec.put("universityName", "");
            rec.put("universityType", "University");
            rec.put("institutionType", "University");
            rec.put("nodeType", "University");
            loadedUnis.add(rec);
            codeMap.put(code, rec);
        }

        long affTotal = 0L;
        for (Map<String, String> row : readGzipCsv("/data/colleges.csv.gz")) {
            String code = row.getOrDefault("aishe_code", "");
            if (code.isEmpty()) continue;
            String state = row.getOrDefault("state", "");
            String uniCode = row.getOrDefault("university_aishe_code", "");

            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("aisheCode", code);
            rec.put("name", row.getOrDefault("name", ""));
            rec.put("state", state);
            rec.put("district", row.getOrDefault("district", ""));
            rec.put("website", row.getOrDefault("website", ""));
            rec.put("establishedYear", row.getOrDefault("established_year", ""));
            rec.put("locationType", row.getOrDefault("location_type", ""));
            rec.put("collegeType", row.getOrDefault("college_type", ""));
            rec.put("management", row.getOrDefault("management", ""));
            rec.put("universityAisheCode", uniCode);
            rec.put("universityName", row.getOrDefault("university_name", ""));
            rec.put("universityType", row.getOrDefault("university_type", ""));
            rec.put("institutionType", "College");
            rec.put("nodeType", "College");
            loadedCols.add(rec);
            codeMap.put(code, rec);

            if (!state.isEmpty()) {
                stateCounts.merge(state, 1L, Long::sum);
            }
            if (!uniCode.isEmpty()) {
                affMap.computeIfAbsent(uniCode, k -> new ArrayList<>()).add(rec);
                if (codeMap.containsKey(uniCode)) {
                    affTotal++;
                }
            }
        }

        List<Map<String, Object>> combined = new ArrayList<>(loadedUnis.size() + loadedCols.size());
        combined.addAll(loadedUnis);
        combined.addAll(loadedCols);

        List<Map<String, Object>> states = stateCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(8)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("state", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                })
                .toList();

        this.universities = loadedUnis;
        this.colleges = loadedCols;
        this.allInstitutions = combined;
        this.byCode = codeMap;
        this.affiliatedByUni = affMap;
        this.topStates = states;
        this.affiliationCount = affTotal;
        this.loaded = true;
        System.out.println("[AisheCatalog] Loaded " + loadedCols.size() + " colleges + " +
                loadedUnis.size() + " universities (" + affTotal + " links) in " +
                (System.currentTimeMillis() - start) + "ms");
    }

    public long getTotalCount() {
        ensureLoaded();
        return allInstitutions.size();
    }

    public Optional<Map<String, Object>> getByCode(String aisheCode) {
        if (aisheCode == null || aisheCode.isBlank()) return Optional.empty();
        ensureLoaded();
        Map<String, Object> found = byCode.get(aisheCode.trim());
        return found == null ? Optional.empty() : Optional.of(new LinkedHashMap<>(found));
    }

    public Map<String, Object> getOverview() {
        ensureLoaded();
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("colleges", (long) colleges.size());
        overview.put("universities", (long) universities.size());
        overview.put("affiliations", affiliationCount);
        overview.put("evidenceTotal", 0L);
        overview.put("evidenceApproved", 0L);
        overview.put("topStates", topStates);
        overview.put("source", "aishe-csv");
        return overview;
    }

    public Optional<Map<String, Object>> getCollegeGraph(String aisheCode) {
        if (aisheCode == null || aisheCode.isBlank()) return Optional.empty();
        ensureLoaded();
        String code = aisheCode.trim();
        Map<String, Object> center = byCode.get(code);
        if (center == null) return Optional.empty();

        boolean isUni = "University".equals(center.get("institutionType"));
        Map<String, Object> graph = new LinkedHashMap<>();
        if (isUni) {
            List<Map<String, Object>> aff = affiliatedByUni.getOrDefault(code, List.of());
            Map<String, Object> uniObj = new LinkedHashMap<>(center);
            uniObj.put("totalAffiliated", (long) aff.size());
            graph.put("center", uniObj);
            graph.put("university", uniObj);
            graph.put("peers", aff.stream().limit(12).map(this::toPeerMap).toList());
            graph.put("isUniversityView", true);
        } else {
            String uniCode = str(center.get("universityAisheCode"));
            Map<String, Object> uni = uniCode.isEmpty() ? null : byCode.get(uniCode);
            List<Map<String, Object>> aff = uniCode.isEmpty() ? List.of() : affiliatedByUni.getOrDefault(uniCode, List.of());
            Map<String, Object> uniObj = null;
            if (uni != null) {
                uniObj = new LinkedHashMap<>(uni);
                uniObj.put("totalAffiliated", (long) aff.size());
            }
            List<Map<String, Object>> peers = aff.stream()
                    .filter(p -> !code.equals(p.get("aisheCode")))
                    .limit(12)
                    .map(this::toPeerMap)
                    .toList();
            graph.put("center", center);
            graph.put("university", uniObj);
            graph.put("peers", peers);
        }
        graph.put("evidenceSummary", Map.of("approved", 0L, "pending", 0L, "total", 0L));
        graph.put("source", "aishe-csv");
        return Optional.of(graph);
    }

    private Map<String, Object> toPeerMap(Map<String, Object> c) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("aisheCode", c.get("aisheCode"));
        p.put("name", c.get("name"));
        p.put("district", c.get("district"));
        p.put("state", c.get("state"));
        p.put("collegeType", c.get("collegeType"));
        return p;
    }

    public Map<String, Object> getPaginated(int page, int size, String typeFilter) {
        ensureLoaded();
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        String safeType = normalizeType(typeFilter);

        List<Map<String, Object>> filtered = allInstitutions.stream()
                .filter(r -> matchesType(r, safeType))
                .sorted(Comparator
                        .<Map<String, Object>>comparingInt(r -> "University".equals(r.get("institutionType")) ? 0 : 1)
                        .thenComparing(r -> str(r.get("name")), String.CASE_INSENSITIVE_ORDER))
                .toList();

        return slicePage(filtered, safePage, safeSize);
    }

    public List<Map<String, Object>> getByState(String state, String typeFilter) {
        ensureLoaded();
        String s = state == null ? "" : state.trim().toLowerCase(Locale.ROOT);
        String safeType = normalizeType(typeFilter);
        return allInstitutions.stream()
                .filter(r -> matchesType(r, safeType) && lower(r.get("state")).equals(s))
                .sorted(Comparator
                        .<Map<String, Object>>comparingInt(r -> "University".equals(r.get("institutionType")) ? 0 : 1)
                        .thenComparing(r -> str(r.get("name")), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Map<String, Object>> getByDistrict(String district) {
        ensureLoaded();
        String d = district == null ? "" : district.trim().toLowerCase(Locale.ROOT);
        return allInstitutions.stream()
                .filter(r -> lower(r.get("district")).equals(d))
                .sorted(Comparator
                        .<Map<String, Object>>comparingInt(r -> "University".equals(r.get("institutionType")) ? 0 : 1)
                        .thenComparing(r -> str(r.get("name")), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Map<String, Object> searchPaginated(String rawQuery, int page, int size, String typeFilter) {
        ensureLoaded();
        String query = rawQuery == null ? "" : rawQuery.trim();
        String qLower = query.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        String safeType = normalizeType(typeFilter);

        if (query.isEmpty()) {
            return getPaginated(safePage, safeSize, safeType);
        }
        if (ACRONYM_ALIASES.containsKey(qLower)) {
            qLower = ACRONYM_ALIASES.get(qLower);
        }

        boolean isCgc = qLower.equals("cgc")
                || qLower.startsWith("cgc ")
                || qLower.contains(" cgc")
                || qLower.contains("chandigarh group of colleges")
                || qLower.equals("chandigarh group");

        if (isCgc) {
            return searchCgc(qLower, safePage, safeSize, safeType);
        }

        final String fq = qLower;
        List<String> allTokens = Arrays.stream(fq.replaceAll("[^a-z0-9\\s-]", " ").split("\\s+"))
                .filter(t -> t.length() >= 2)
                .distinct()
                .limit(6)
                .toList();

        List<Map<String, Object>> hits = new ArrayList<>();
        for (Map<String, Object> r : allInstitutions) {
            if (!matchesType(r, safeType)) continue;
            String lName = lower(r.get("name"));
            String lDist = lower(r.get("district"));
            String lState = lower(r.get("state"));
            String lCode = lower(r.get("aisheCode"));
            String blob = lName + " " + lDist + " " + lState + " " + lower(r.get("website"));

            boolean hit = lName.contains(fq) || lDist.contains(fq) || lState.contains(fq) || lCode.equals(fq)
                    || (allTokens.size() > 1 && allTokens.stream().allMatch(blob::contains));
            if (hit) hits.add(r);
        }

        if (hits.isEmpty()) {
            List<String> meaningTokens = allTokens.stream().filter(t -> !STOP_TOKENS.contains(t)).toList();
            if (!meaningTokens.isEmpty() && !meaningTokens.equals(allTokens)) {
                for (Map<String, Object> r : allInstitutions) {
                    if (!matchesType(r, safeType)) continue;
                    String blob = lower(r.get("name")) + " " + lower(r.get("district")) + " "
                            + lower(r.get("state")) + " " + lower(r.get("website"));
                    if (meaningTokens.stream().allMatch(blob::contains)) hits.add(r);
                }
            }
        }

        hits.sort((a, b) -> {
            int sa = rankSearch(a, fq);
            int sb = rankSearch(b, fq);
            if (sa != sb) return Integer.compare(sb, sa);
            return str(a.get("name")).compareToIgnoreCase(str(b.get("name")));
        });

        return slicePage(hits, safePage, safeSize);
    }

    private int rankSearch(Map<String, Object> r, String fq) {
        String lName = lower(r.get("name"));
        int score = lName.equals(fq) ? 100 : (lName.startsWith(fq) ? 60 : (lName.contains(fq) ? 40 : 20));
        if ("University".equals(r.get("institutionType"))) score += 25;
        if (!str(r.get("website")).isBlank()) score += 3;
        return score;
    }

    private Map<String, Object> searchCgc(String qLower, int page, int size, String safeType) {
        boolean wantsJhanjeri = qLower.contains("jhanjeri");
        boolean wantsLandran = qLower.contains("landran");

        List<Map<String, Object>> hits = new ArrayList<>();
        for (Map<String, Object> r : allInstitutions) {
            if (!matchesType(r, safeType)) continue;
            if (!matchesCgc(r, wantsJhanjeri, wantsLandran)) continue;
            hits.add(r);
        }

        hits.sort((a, b) -> {
            int sa = rankCgc(a, wantsJhanjeri, wantsLandran);
            int sb = rankCgc(b, wantsJhanjeri, wantsLandran);
            if (sa != sb) return Integer.compare(sb, sa);
            return str(a.get("name")).compareToIgnoreCase(str(b.get("name")));
        });

        return slicePage(hits, page, size);
    }

    private boolean matchesCgc(Map<String, Object> r, boolean wantsJhanjeri, boolean wantsLandran) {
        String lName = lower(r.get("name"));
        String lWeb = lower(r.get("website"));
        String lState = lower(r.get("state"));
        String lDist = lower(r.get("district"));
        boolean isGroup = lWeb.contains("cgc.ac.in")
                || lWeb.contains("cgc.edu.in")
                || CGC_WORD.matcher(lName).matches()
                || ("punjab".equals(lState) && "s.a.s nagar".equals(lDist)
                    && (lName.contains("jhanjeri") || lName.contains("landran")));
        if (!isGroup) return false;
        if (wantsJhanjeri && !lName.contains("jhanjeri") && !lWeb.contains("cgc.ac.in")) return false;
        if (wantsLandran && !lName.contains("landran") && !lWeb.contains("cgc.edu.in")) return false;
        return true;
    }

    private int rankCgc(Map<String, Object> r, boolean wantsJhanjeri, boolean wantsLandran) {
        String lName = lower(r.get("name"));
        if (wantsJhanjeri && lName.contains("jhanjeri")) return 100;
        if (wantsLandran && lName.contains("landran")) return 100;
        if (lName.contains("jhanjeri")) return 60;
        if (CGC_WORD.matcher(lName).matches()) return 55;
        return 30;
    }

    public List<Map<String, Object>> findMatchingColleges(GraphService.ParsedQuery pq, int limit) {
        if (pq == null || pq.isGreeting || !pq.hasCollegeIntent) return List.of();
        ensureLoaded();
        int safeLimit = Math.max(1, Math.min(limit, 10));

        if (pq.wantsCgcGroup) {
            List<Map<String, Object>> cgc = new ArrayList<>();
            for (Map<String, Object> r : colleges) {
                if (!matchesCgc(r, pq.wantsJhanjeri, pq.wantsLandran)) continue;
                String lName = lower(r.get("name"));
                if (!pq.streamTerms.isEmpty() && pq.streamTerms.stream().noneMatch(lName::contains)) continue;
                cgc.add(r);
            }
            if (cgc.isEmpty() && !pq.streamTerms.isEmpty()) {
                for (Map<String, Object> r : colleges) {
                    if (matchesCgc(r, pq.wantsJhanjeri, pq.wantsLandran)) cgc.add(r);
                }
            }
            cgc.sort((a, b) -> {
                int sa = rankCgc(a, pq.wantsJhanjeri, pq.wantsLandran);
                int sb = rankCgc(b, pq.wantsJhanjeri, pq.wantsLandran);
                if (sa != sb) return Integer.compare(sb, sa);
                return str(a.get("name")).compareToIgnoreCase(str(b.get("name")));
            });
            return cgc.stream().limit(safeLimit).map(r -> enrichMatch(r, pq.displayKeywords)).collect(Collectors.toList());
        }

        List<Pattern> customPatterns = pq.customKeywords.stream()
                .map(kw -> kw.replaceAll("[^a-z0-9-]", ""))
                .filter(s -> !s.isBlank())
                .map(s -> Pattern.compile("(?i).*\\b" + Pattern.quote(s) + "\\b.*"))
                .toList();

        boolean wantsChd = pq.locations.contains("chandigarh");
        List<Map<String, Object>> rows = filterForYumiko(pq, customPatterns, wantsChd);
        if (rows.isEmpty() && !customPatterns.isEmpty() && (!pq.locations.isEmpty() || !pq.streamTerms.isEmpty())) {
            rows = filterForYumiko(pq, List.of(), wantsChd);
        }

        rows.sort((a, b) -> {
            int sa = rankYumiko(a, wantsChd);
            int sb = rankYumiko(b, wantsChd);
            if (sa != sb) return Integer.compare(sb, sa);
            return str(a.get("name")).compareToIgnoreCase(str(b.get("name")));
        });

        return rows.stream().limit(safeLimit).map(r -> enrichMatch(r, pq.displayKeywords)).collect(Collectors.toList());
    }

    private List<Map<String, Object>> filterForYumiko(
            GraphService.ParsedQuery pq, List<Pattern> customPatterns, boolean wantsChd) {
        boolean hasLoc = !pq.locations.isEmpty();
        boolean hasStream = !pq.streamTerms.isEmpty();
        boolean hasMgmt = pq.managementFilter != null;
        boolean hasCustom = !customPatterns.isEmpty();

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : allInstitutions) {
            String lName = lower(r.get("name"));
            String lState = lower(r.get("state"));
            String lDist = lower(r.get("district"));
            String lMgmt = lower(r.get("management"));
            String lUni = lower(r.get("universityName"));
            String lWeb = lower(r.get("website"));

            if (hasLoc) {
                boolean locOk = false;
                for (String loc : pq.locations) {
                    boolean townHit = ("jhanjeri".equals(loc) || "landran".equals(loc)
                            || "kharar".equals(loc) || "rajpura".equals(loc)) && lName.contains(loc);
                    boolean chdTricity = wantsChd && lName.contains("chandigarh")
                            && ("chandigarh".equals(lState) || "punjab".equals(lState));
                    if (lState.equals(loc) || lDist.equals(loc) || townHit || chdTricity) {
                        locOk = true;
                        break;
                    }
                }
                if (!locOk) continue;
            }
            if (hasStream && pq.streamTerms.stream().noneMatch(lName::contains)) continue;
            if (hasMgmt && !lMgmt.contains(pq.managementFilter)) continue;
            if (hasCustom) {
                boolean anyKw = false;
                for (Pattern p : customPatterns) {
                    if (p.matcher(lName).matches() || p.matcher(lUni).matches() || p.matcher(lWeb).matches()) {
                        anyKw = true;
                        break;
                    }
                }
                if (!anyKw) continue;
            }
            out.add(r);
        }
        return out;
    }

    private int rankYumiko(Map<String, Object> r, boolean wantsChd) {
        int score = 0;
        if (wantsChd && "chandigarh".equals(lower(r.get("state")))) score += 40;
        if (lower(r.get("management")).contains("government")) score += 8;
        if ("University".equals(r.get("nodeType"))) score += 6;
        if (!str(r.get("website")).isBlank()) score += 3;
        return score;
    }

    private Map<String, Object> enrichMatch(Map<String, Object> row, List<String> matched) {
        Map<String, Object> clean = new LinkedHashMap<>(row);
        clean.put("matched", matched);
        clean.put("approvedAvg", null);
        return clean;
    }

    private Map<String, Object> slicePage(List<Map<String, Object>> all, int page, int size) {
        long total = all.size();
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        List<Map<String, Object>> content = new ArrayList<>(all.subList(from, to));
        int totalPages = (int) Math.ceil((double) total / Math.max(1, size));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("content", content);
        map.put("number", page);
        map.put("size", size);
        map.put("totalElements", total);
        map.put("totalPages", totalPages);
        map.put("first", page == 0);
        map.put("last", page >= Math.max(0, totalPages - 1));
        return map;
    }

    private boolean matchesType(Map<String, Object> r, String safeType) {
        return "all".equals(safeType) || lower(r.get("institutionType")).equals(safeType);
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) return "all";
        String t = type.trim().toLowerCase(Locale.ROOT);
        return (t.equals("university") || t.equals("college")) ? t : "all";
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String lower(Object o) {
        return str(o).toLowerCase(Locale.ROOT);
    }

    private List<Map<String, String>> readGzipCsv(String resourcePath) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (InputStream raw = AisheCatalogService.class.getResourceAsStream(resourcePath)) {
            if (raw == null) {
                System.err.println("[AisheCatalog] Missing resource: " + resourcePath);
                return rows;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8))) {
                List<String> headers = readCsvRecord(reader);
                if (headers == null || headers.isEmpty()) return rows;
                for (int i = 0; i < headers.size(); i++) {
                    String h = headers.get(i).replace("\uFEFF", "").trim();
                    headers.set(i, h);
                }
                List<String> fields;
                while ((fields = readCsvRecord(reader)) != null) {
                    if (fields.isEmpty()) continue;
                    Map<String, String> map = new LinkedHashMap<>(headers.size());
                    for (int i = 0; i < headers.size(); i++) {
                        map.put(headers.get(i), i < fields.size() ? fields.get(i).trim() : "");
                    }
                    rows.add(map);
                }
            }
        } catch (Exception ex) {
            System.err.println("[AisheCatalog] Failed to read " + resourcePath + ": " + ex.getMessage());
        }
        return rows;
    }

    /** RFC-4180 CSV record reader supporting quoted fields, escaped quotes, and embedded newlines. */
    private static List<String> readCsvRecord(BufferedReader reader) throws Exception {
        String line = reader.readLine();
        if (line == null) return null;
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        while (true) {
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                            cur.append('"');
                            i++;
                        } else {
                            inQuotes = false;
                        }
                    } else {
                        cur.append(c);
                    }
                } else if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    fields.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
            if (!inQuotes) break;
            cur.append('\n');
            line = reader.readLine();
            if (line == null) break;
        }
        fields.add(cur.toString());
        return fields;
    }
}
