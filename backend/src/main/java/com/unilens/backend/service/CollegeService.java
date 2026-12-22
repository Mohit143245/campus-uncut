package com.unilens.backend.service;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class CollegeService {

    private static final String UNIFIED_PROJECTION =
            "CALL () { " +
            "  MATCH (c:College) " +
            "  RETURN c.aishe_code AS aisheCode, c.name AS name, c.state AS state, " +
            "    c.district AS district, c.website AS website, c.established_year AS establishedYear, " +
            "    c.location_type AS locationType, c.college_type AS collegeType, c.management AS management, " +
            "    c.university_aishe_code AS universityAisheCode, c.university_name AS universityName, " +
            "    c.university_type AS universityType, 'College' AS institutionType " +
            "  UNION ALL " +
            "  MATCH (u:University) " +
            "  RETURN u.aishe_code AS aisheCode, u.name AS name, u.state AS state, " +
            "    u.district AS district, u.website AS website, u.established_year AS establishedYear, " +
            "    coalesce(u.location_type, '') AS locationType, " +
            "    'University' AS collegeType, '' AS management, " +
            "    '' AS universityAisheCode, '' AS universityName, " +
            "    'University' AS universityType, 'University' AS institutionType " +
            "} " +
            "WITH aisheCode, name, state, district, website, establishedYear, locationType, " +
            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType ";

    // Common student-searched acronyms & rebranded campus aliases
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

    private static final Set<String> STOP_TOKENS = Set.of("of", "the", "and", "in", "at", "for", "college", "colleges", "university", "group");

    private final Neo4jClient neo4jClient;
    private final AisheCatalogService aisheCatalog;

    public CollegeService(Neo4jClient neo4jClient, AisheCatalogService aisheCatalog) {
        this.neo4jClient = neo4jClient;
        this.aisheCatalog = aisheCatalog;
    }

    public long getCollegeCount() {
        try {
            Long c = neo4jClient.query("MATCH (c:College) RETURN count(c) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            Long u = neo4jClient.query("MATCH (u:University) RETURN count(u) AS cnt")
                    .fetchAs(Long.class).one().orElse(0L);
            long total = c + u;
            return total > 0 ? total : aisheCatalog.getTotalCount();
        } catch (Exception ex) {
            return aisheCatalog.getTotalCount();
        }
    }

    public Optional<Map<String, Object>> getInstitutionByCode(String aisheCode) {
        if (aisheCode == null || aisheCode.isBlank()) {
            return Optional.empty();
        }
        String code = aisheCode.trim();
        try {
            Optional<Map<String, Object>> college = neo4jClient.query(
                            "MATCH (c:College {aishe_code: $code}) " +
                            "RETURN c.aishe_code AS aisheCode, c.name AS name, c.state AS state, " +
                            "  c.district AS district, c.website AS website, c.established_year AS establishedYear, " +
                            "  c.location_type AS locationType, c.college_type AS collegeType, c.management AS management, " +
                            "  c.university_aishe_code AS universityAisheCode, c.university_name AS universityName, " +
                            "  c.university_type AS universityType, 'College' AS institutionType LIMIT 1")
                    .bind(code).to("code")
                    .fetch().one();
            if (college.isPresent()) {
                return college;
            }
            Optional<Map<String, Object>> uni = neo4jClient.query(
                            "MATCH (u:University {aishe_code: $code}) " +
                            "RETURN u.aishe_code AS aisheCode, u.name AS name, u.state AS state, " +
                            "  u.district AS district, u.website AS website, u.established_year AS establishedYear, " +
                            "  coalesce(u.location_type, '') AS locationType, 'University' AS collegeType, '' AS management, " +
                            "  '' AS universityAisheCode, '' AS universityName, 'University' AS universityType, " +
                            "  'University' AS institutionType LIMIT 1")
                    .bind(code).to("code")
                    .fetch().one();
            if (uni.isPresent()) {
                return uni;
            }
            return aisheCatalog.getByCode(code);
        } catch (Exception ex) {
            return aisheCatalog.getByCode(code);
        }
    }

    public List<Map<String, Object>> searchInstitutions(String name, String typeFilter) {
        Map<String, Object> page = searchInstitutionsPaginated(name, 0, 50, typeFilter);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
        return content;
    }

    public Map<String, Object> searchInstitutionsPaginated(
            String rawQuery, int page, int size, String typeFilter) {
        try {
            Map<String, Object> res = searchInstitutionsPaginatedNeo4j(rawQuery, page, size, typeFilter);
            Object totalObj = res.get("totalElements");
            if (totalObj instanceof Number n && n.longValue() > 0) {
                return res;
            }
            // Fall back to bundled CSV if Neo4j is empty (e.g. unseeded AuraDB)
            return aisheCatalog.searchPaginated(rawQuery, page, size, typeFilter);
        } catch (Exception ex) {
            return aisheCatalog.searchPaginated(rawQuery, page, size, typeFilter);
        }
    }

    private Map<String, Object> searchInstitutionsPaginatedNeo4j(
            String rawQuery, int page, int size, String typeFilter) {

        String query = rawQuery == null ? "" : rawQuery.trim();
        String lower = query.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        long skip = (long) safePage * safeSize;
        String safeType = normalizeType(typeFilter);

        if (query.isEmpty()) {
            return getInstitutionsPaginated(safePage, safeSize, safeType);
        }

        // Expand exact acronyms (lpu -> lovely professional university, etc.)
        if (ACRONYM_ALIASES.containsKey(lower)) {
            lower = ACRONYM_ALIASES.get(lower);
        }

        // Special CGC / Chandigarh Group of Colleges campus handling:
        // In AISHE, CGC Jhanjeri colleges are stored without "CGC" in their name but share www.cgc.ac.in,
        // and CGC Landran colleges share www.cgc.edu.in or "cgc" in their name.
        boolean isCgcQuery = lower.equals("cgc")
                || lower.startsWith("cgc ")
                || lower.contains(" cgc")
                || lower.contains("chandigarh group of colleges")
                || lower.equals("chandigarh group");

        if (isCgcQuery) {
            return searchCgcGroup(lower, safePage, safeSize, safeType);
        }

        List<String> allTokens = Arrays.stream(lower.replaceAll("[^a-z0-9\\s-]", " ").split("\\s+"))
                .filter(t -> t.length() >= 2)
                .distinct()
                .limit(6)
                .toList();

        // Keep meaningful tokens for domain/smart matching if query has filler words
        List<String> tokens = allTokens.stream()
                .filter(t -> !STOP_TOKENS.contains(t))
                .toList();
        if (tokens.isEmpty()) {
            tokens = allTokens;
        }

        String whereClause =
                "WHERE ($type = 'all' OR toLower(institutionType) = $type) " +
                "AND (toLower(coalesce(name,'')) CONTAINS $q " +
                "  OR toLower(coalesce(district,'')) CONTAINS $q " +
                "  OR toLower(coalesce(state,'')) CONTAINS $q " +
                "  OR toLower(coalesce(aisheCode,'')) = $q " +
                "  OR (size($allTokens) > 1 AND all(t IN $allTokens WHERE toLower(coalesce(name,'') + ' ' + coalesce(district,'') + ' ' + coalesce(state,'') + ' ' + coalesce(website,'')) CONTAINS t))) ";

        long total = neo4jClient.query(
                        UNIFIED_PROJECTION + whereClause + "RETURN count(*) AS cnt")
                .bind(safeType).to("type")
                .bind(lower).to("q")
                .bind(allTokens).to("allTokens")
                .fetchAs(Long.class).one().orElse(0L);

        List<Map<String, Object>> content = new ArrayList<>(neo4jClient.query(
                        UNIFIED_PROJECTION + whereClause +
                        "WITH aisheCode, name, state, district, website, establishedYear, locationType, " +
                        "  collegeType, management, universityAisheCode, universityName, universityType, institutionType, " +
                        "  CASE WHEN toLower(coalesce(name,'')) = $q THEN 100 " +
                        "       WHEN toLower(coalesce(name,'')) STARTS WITH $q THEN 60 " +
                        "       WHEN toLower(coalesce(name,'')) CONTAINS $q THEN 40 " +
                        "       ELSE 20 END AS matchScore, " +
                        "  CASE WHEN institutionType = 'University' THEN 25 ELSE 0 END AS uniBoost, " +
                        "  CASE WHEN website IS NOT NULL AND trim(website) <> '' THEN 3 ELSE 0 END AS webBoost " +
                        "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                        "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                        "ORDER BY (matchScore + uniBoost + webBoost) DESC, name ASC " +
                        "SKIP $skip LIMIT $lim")
                .bind(safeType).to("type")
                .bind(lower).to("q")
                .bind(allTokens).to("allTokens")
                .bind(skip).to("skip")
                .bind(safeSize).to("lim")
                .fetch().all());

        // Broaden gracefully if strict phrase + all-tokens found nothing (e.g. minor extra word like "university")
        if (total == 0 && !tokens.isEmpty() && !tokens.equals(allTokens)) {
            String fallbackWhere =
                    "WHERE ($type = 'all' OR toLower(institutionType) = $type) " +
                    "AND all(t IN $tokens WHERE toLower(coalesce(name,'') + ' ' + coalesce(district,'') + ' ' + coalesce(state,'') + ' ' + coalesce(website,'')) CONTAINS t) ";

            total = neo4jClient.query(UNIFIED_PROJECTION + fallbackWhere + "RETURN count(*) AS cnt")
                    .bind(safeType).to("type")
                    .bind(tokens).to("tokens")
                    .fetchAs(Long.class).one().orElse(0L);

            content = new ArrayList<>(neo4jClient.query(
                            UNIFIED_PROJECTION + fallbackWhere +
                            "WITH aisheCode, name, state, district, website, establishedYear, locationType, " +
                            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType, " +
                            "  CASE WHEN institutionType = 'University' THEN 25 ELSE 0 END AS uniBoost, " +
                            "  CASE WHEN website IS NOT NULL AND trim(website) <> '' THEN 3 ELSE 0 END AS webBoost " +
                            "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                            "ORDER BY (uniBoost + webBoost) DESC, name ASC " +
                            "SKIP $skip LIMIT $lim")
                    .bind(safeType).to("type")
                    .bind(tokens).to("tokens")
                    .bind(skip).to("skip")
                    .bind(safeSize).to("lim")
                    .fetch().all());
        }

        return buildPage(content, safePage, safeSize, total);
    }

    /**
     * Dedicated exact domain/campus matching for CGC (Chandigarh Group of Colleges — Jhanjeri & Landran).
     * Avoids unrelated colleges like Chhattisgarh or Lucknow "cgclko".
     */
    private Map<String, Object> searchCgcGroup(String lower, int page, int size, String safeType) {
        boolean wantsJhanjeri = lower.contains("jhanjeri");
        boolean wantsLandran = lower.contains("landran");
        long skip = (long) page * size;

        String cgcWhere =
                "WHERE ($type = 'all' OR toLower(institutionType) = $type) " +
                "AND (toLower(coalesce(website,'')) CONTAINS 'cgc.ac.in' " +
                "  OR toLower(coalesce(website,'')) CONTAINS 'cgc.edu.in' " +
                "  OR toLower(coalesce(name,'')) =~ '(?i).*\\\\bcgc\\\\b.*' " +
                "  OR (toLower(coalesce(state,'')) = 'punjab' AND toLower(coalesce(district,'')) = 's.a.s nagar' " +
                "      AND (toLower(coalesce(name,'')) CONTAINS 'jhanjeri' OR toLower(coalesce(name,'')) CONTAINS 'landran'))) " +
                "AND (NOT $wantsJhanjeri OR toLower(coalesce(name,'')) CONTAINS 'jhanjeri' OR toLower(coalesce(website,'')) CONTAINS 'cgc.ac.in') " +
                "AND (NOT $wantsLandran OR toLower(coalesce(name,'')) CONTAINS 'landran' OR toLower(coalesce(website,'')) CONTAINS 'cgc.edu.in') ";

        long total = neo4jClient.query(UNIFIED_PROJECTION + cgcWhere + "RETURN count(*) AS cnt")
                .bind(safeType).to("type")
                .bind(wantsJhanjeri).to("wantsJhanjeri")
                .bind(wantsLandran).to("wantsLandran")
                .fetchAs(Long.class).one().orElse(0L);

        List<Map<String, Object>> content = new ArrayList<>(neo4jClient.query(
                        UNIFIED_PROJECTION + cgcWhere +
                        "WITH aisheCode, name, state, district, website, establishedYear, locationType, " +
                        "  collegeType, management, universityAisheCode, universityName, universityType, institutionType, " +
                        "  CASE WHEN $wantsJhanjeri AND toLower(coalesce(name,'')) CONTAINS 'jhanjeri' THEN 100 " +
                        "       WHEN $wantsLandran AND toLower(coalesce(name,'')) CONTAINS 'landran' THEN 100 " +
                        "       WHEN toLower(coalesce(name,'')) CONTAINS 'jhanjeri' THEN 60 " +
                        "       WHEN toLower(coalesce(name,'')) =~ '(?i).*\\\\bcgc\\\\b.*' THEN 55 " +
                        "       ELSE 30 END AS rankScore " +
                        "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                        "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                        "ORDER BY rankScore DESC, name ASC " +
                        "SKIP $skip LIMIT $lim")
                .bind(safeType).to("type")
                .bind(wantsJhanjeri).to("wantsJhanjeri")
                .bind(wantsLandran).to("wantsLandran")
                .bind(skip).to("skip")
                .bind(size).to("lim")
                .fetch().all());

        return buildPage(content, page, size, total);
    }

    public Map<String, Object> getInstitutionsPaginated(int page, int size, String typeFilter) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        long skip = (long) safePage * safeSize;
        String safeType = normalizeType(typeFilter);

        try {
            String whereClause = "WHERE ($type = 'all' OR toLower(institutionType) = $type) ";

            long total = neo4jClient.query(UNIFIED_PROJECTION + whereClause + "RETURN count(*) AS cnt")
                    .bind(safeType).to("type")
                    .fetchAs(Long.class).one().orElse(0L);

            if (total == 0) {
                return aisheCatalog.getPaginated(safePage, safeSize, safeType);
            }

            String orderBy = "university".equals(safeType)
                    ? "ORDER BY name ASC "
                    : "ORDER BY CASE WHEN institutionType = 'University' THEN 0 ELSE 1 END, name ASC ";

            List<Map<String, Object>> content = new ArrayList<>(neo4jClient.query(
                            UNIFIED_PROJECTION + whereClause +
                            "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                            orderBy +
                            "SKIP $skip LIMIT $lim")
                    .bind(safeType).to("type")
                    .bind(skip).to("skip")
                    .bind(safeSize).to("lim")
                    .fetch().all());

            return buildPage(content, safePage, safeSize, total);
        } catch (Exception ex) {
            return aisheCatalog.getPaginated(safePage, safeSize, safeType);
        }
    }

    public List<Map<String, Object>> getInstitutionsByState(String state, String typeFilter) {
        String s = state == null ? "" : state.trim().toLowerCase(Locale.ROOT);
        String safeType = normalizeType(typeFilter);
        try {
            List<Map<String, Object>> rows = new ArrayList<>(neo4jClient.query(
                            UNIFIED_PROJECTION +
                            "WHERE ($type = 'all' OR toLower(institutionType) = $type) " +
                            "AND toLower(coalesce(state,'')) = $state " +
                            "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                            "ORDER BY CASE WHEN institutionType = 'University' THEN 0 ELSE 1 END, name ASC")
                    .bind(safeType).to("type")
                    .bind(s).to("state")
                    .fetch().all());
            return rows.isEmpty() ? aisheCatalog.getByState(state, typeFilter) : rows;
        } catch (Exception ex) {
            return aisheCatalog.getByState(state, typeFilter);
        }
    }

    public List<Map<String, Object>> getInstitutionsByDistrict(String district) {
        String d = district == null ? "" : district.trim().toLowerCase(Locale.ROOT);
        try {
            List<Map<String, Object>> rows = new ArrayList<>(neo4jClient.query(
                            UNIFIED_PROJECTION +
                            "WHERE toLower(coalesce(district,'')) = $district " +
                            "RETURN aisheCode, name, state, district, website, establishedYear, locationType, " +
                            "  collegeType, management, universityAisheCode, universityName, universityType, institutionType " +
                            "ORDER BY CASE WHEN institutionType = 'University' THEN 0 ELSE 1 END, name ASC")
                    .bind(d).to("district")
                    .fetch().all());
            return rows.isEmpty() ? aisheCatalog.getByDistrict(district) : rows;
        } catch (Exception ex) {
            return aisheCatalog.getByDistrict(district);
        }
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) return "all";
        String t = type.trim().toLowerCase(Locale.ROOT);
        if (t.equals("university") || t.equals("college")) return t;
        return "all";
    }

    private Map<String, Object> buildPage(List<Map<String, Object>> content, int page, int size, long total) {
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
}
