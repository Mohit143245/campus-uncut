package com.unilens.backend.service;

import com.unilens.backend.model.Student;
import com.unilens.backend.repository.StudentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final long SESSION_TTL_MS = 7L * 24 * 60 * 60 * 1000; // 7 days
    private static final long RESET_TTL_MS = 15L * 60 * 1000; // 15 minutes
    private static final int PBKDF2_ITERS = 65_536;
    private static final int KEY_BITS = 256;

    private final StudentRepository studentRepository;
    private final SecureRandom random = new SecureRandom();
    private final boolean demoResetCodeEnabled;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    public AuthService(
            StudentRepository studentRepository,
            @Value("${unilens.auth.demo-reset-code:false}") boolean demoResetCodeEnabled) {
        this.studentRepository = studentRepository;
        this.demoResetCodeEnabled = demoResetCodeEnabled;
    }

    public Map<String, Object> loginWithGoogle(String idToken, String expectedClientId) {
        if (expectedClientId == null || expectedClientId.isBlank()) {
            throw new IllegalArgumentException("Google Sign-In is not configured on the server yet.");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Missing Google sign-in token.");
        }
        String body;
        try {
            String url = "https://oauth2.googleapis.com/tokeninfo?id_token="
                    + URLEncoder.encode(idToken.trim(), StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                throw new IllegalArgumentException("Google token verification failed. Please try signing in again.");
            }
            body = resp.body();
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Could not reach Google to verify your sign-in. Please retry.");
        }

        String aud = extractJsonField(body, "aud");
        String email = normalizeEmail(extractJsonField(body, "email"));
        String verified = extractJsonField(body, "email_verified");
        String name = extractJsonField(body, "name");

        if (aud == null || !aud.equals(expectedClientId.trim())) {
            throw new IllegalArgumentException("Google Sign-In client mismatch. Check GOOGLE_OAUTH_CLIENT_ID in Vercel.");
        }
        if (!"true".equalsIgnoreCase(verified) || email.isEmpty()) {
            throw new IllegalArgumentException("Your Google account email must be verified.");
        }

        Student student = studentRepository.findById(email).orElseGet(() -> {
            Student s = new Student();
            s.setEmail(email);
            s.setFullName((name == null || name.isBlank()) ? email.split("@")[0] : name.trim());
            s.setAuthProvider("GOOGLE");
            s.setCreatedAt(Instant.now().toString());
            return s;
        });
        if (student.getFullName() == null || student.getFullName().isBlank()) {
            student.setFullName((name == null || name.isBlank()) ? email.split("@")[0] : name.trim());
        }
        issueSession(student);
        studentRepository.save(student);
        return authResponse(student);
    }

    private static String extractJsonField(String json, String field) {
        if (json == null) return null;
        String key = "\"" + field + "\"";
        int idx = json.indexOf(key);
        if (idx == -1) return null;
        int colon = json.indexOf(':', idx + key.length());
        if (colon == -1) return null;
        int p = colon + 1;
        while (p < json.length() && Character.isWhitespace(json.charAt(p))) p++;
        if (p >= json.length()) return null;
        if (json.charAt(p) != '"') {
            int end = p;
            while (end < json.length() && ",}\r\n\t ".indexOf(json.charAt(end)) == -1) end++;
            String prim = json.substring(p, end).trim();
            return "null".equals(prim) ? null : prim;
        }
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
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (p + 4 <= json.length()) {
                            try { sb.append((char) Integer.parseInt(json.substring(p, p + 4), 16)); }
                            catch (NumberFormatException ignored) {}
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

    public Map<String, Object> register(String rawName, String rawEmail, String password) {
        String email = normalizeEmail(rawEmail);
        String name = rawName == null ? "" : rawName.trim();

        validateEmail(email);
        if (name.length() < 2) {
            throw new IllegalArgumentException("Please enter your full name (at least 2 characters).");
        }
        validatePassword(password);

        if (studentRepository.existsById(email)) {
            throw new IllegalArgumentException("An account with this email already exists. Try logging in or resetting your password.");
        }

        byte[] salt = new byte[16];
        random.nextBytes(salt);

        Student student = new Student();
        student.setEmail(email);
        student.setFullName(name);
        student.setPasswordSalt(Base64.getEncoder().encodeToString(salt));
        student.setPasswordHash(hashPassword(password, salt));
        student.setAuthProvider("EMAIL");
        student.setCreatedAt(Instant.now().toString());
        issueSession(student);
        studentRepository.save(student);

        return authResponse(student);
    }

    public Map<String, Object> login(String rawEmail, String password) {
        String email = normalizeEmail(rawEmail);
        validateEmail(email);
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Please enter your password.");
        }

        Student student = studentRepository.findById(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password."));

        if (student.getPasswordHash() == null || student.getPasswordSalt() == null) {
            throw new IllegalArgumentException("No password is set for this account yet. Use Forgot Password to set one.");
        }

        byte[] salt = Base64.getDecoder().decode(student.getPasswordSalt());
        String candidate = hashPassword(password, salt);
        if (!MessageDigest.isEqual(
                candidate.getBytes(StandardCharsets.UTF_8),
                student.getPasswordHash().getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Invalid email or password.");
        }

        issueSession(student);
        studentRepository.save(student);
        return authResponse(student);
    }

    public boolean isDemoResetCodeEnabled() {
        return demoResetCodeEnabled;
    }

    public Map<String, Object> requestPasswordReset(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        validateEmail(email);

        if (!demoResetCodeEnabled) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("smtpConfigured", false);
            out.put("message", "Password reset email is not enabled yet. Please contact Mohitsingh2118@hotmail.com via Help to reset your password.");
            return out;
        }

        Student student = studentRepository.findById(email)
                .orElseThrow(() -> new IllegalArgumentException("No student account found with that email."));

        String code = String.format("%06d", random.nextInt(1_000_000));
        student.setResetCode(code);
        student.setResetExpiresAt(System.currentTimeMillis() + RESET_TTL_MS);
        studentRepository.save(student);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("smtpConfigured", false);
        out.put("message", "Reset code generated (valid for 15 minutes).");
        out.put("demoResetCode", code);
        return out;
    }

    public Map<String, Object> resetPassword(String rawEmail, String resetCode, String newPassword) {
        String email = normalizeEmail(rawEmail);
        validateEmail(email);
        validatePassword(newPassword);

        if (resetCode == null || resetCode.isBlank()) {
            throw new IllegalArgumentException("Enter the 6-digit reset code.");
        }

        Student student = studentRepository.findById(email)
                .orElseThrow(() -> new IllegalArgumentException("No account found with that email."));

        long now = System.currentTimeMillis();
        if (student.getResetCode() == null || student.getResetExpiresAt() == null
                || student.getResetExpiresAt() < now
                || !student.getResetCode().equals(resetCode.trim())) {
            throw new IllegalArgumentException("Invalid or expired reset code.");
        }

        byte[] salt = new byte[16];
        random.nextBytes(salt);
        student.setPasswordSalt(Base64.getEncoder().encodeToString(salt));
        student.setPasswordHash(hashPassword(newPassword, salt));
        student.setResetCode(null);
        student.setResetExpiresAt(null);
        issueSession(student);
        studentRepository.save(student);

        return authResponse(student);
    }

    public Map<String, Object> changePassword(Student student, String currentPassword, String newPassword) {
        validatePassword(newPassword);
        if (student.getPasswordHash() != null && student.getPasswordSalt() != null) {
            if (currentPassword == null || currentPassword.isEmpty()) {
                throw new IllegalArgumentException("Please enter your current password.");
            }
            byte[] salt = Base64.getDecoder().decode(student.getPasswordSalt());
            String candidate = hashPassword(currentPassword, salt);
            if (!MessageDigest.isEqual(
                    candidate.getBytes(StandardCharsets.UTF_8),
                    student.getPasswordHash().getBytes(StandardCharsets.UTF_8))) {
                throw new IllegalArgumentException("Current password is incorrect.");
            }
        }
        byte[] newSalt = new byte[16];
        random.nextBytes(newSalt);
        student.setPasswordSalt(Base64.getEncoder().encodeToString(newSalt));
        student.setPasswordHash(hashPassword(newPassword, newSalt));
        studentRepository.save(student);
        return Map.of("message", "Password updated successfully.");
    }

    public Optional<Student> resolveSession(String authHeader) {
        String token = extractBearerToken(authHeader);
        if (token == null) return Optional.empty();
        Optional<Student> opt = studentRepository.findBySessionToken(token);
        if (opt.isEmpty()) return Optional.empty();
        Student s = opt.get();
        if (s.getSessionExpiresAt() == null || s.getSessionExpiresAt() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(s);
    }

    public void logout(String authHeader) {
        resolveSession(authHeader).ifPresent(student -> {
            student.setSessionToken(null);
            student.setSessionExpiresAt(null);
            studentRepository.save(student);
        });
    }

    public Map<String, Object> publicProfile(Student student) {
        return Map.of(
                "email", student.getEmail(),
                "fullName", student.getFullName() == null ? "Student" : student.getFullName(),
                "authProvider", student.getAuthProvider() == null ? "EMAIL" : student.getAuthProvider()
        );
    }

    private Map<String, Object> authResponse(Student student) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("token", student.getSessionToken());
        map.put("student", publicProfile(student));
        return map;
    }

    private void issueSession(Student student) {
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        student.setSessionToken(Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes));
        student.setSessionExpiresAt(System.currentTimeMillis() + SESSION_TTL_MS);
    }

    private String hashPassword(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERS, KEY_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return Base64.getEncoder().encodeToString(skf.generateSecret(spec).getEncoded());
        } catch (Exception ex) {
            throw new IllegalStateException("Password hashing failed.", ex);
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateEmail(String email) {
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
    }

    private String extractBearerToken(String header) {
        if (header == null || header.isBlank()) return null;
        if (header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = header.substring(7).trim();
            return t.isEmpty() ? null : t;
        }
        return null;
    }
}
