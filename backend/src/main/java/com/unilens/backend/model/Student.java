package com.unilens.backend.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("Student")
public class Student {

    @Id
    private String email; // normalized lowercase

    private String fullName;
    private String passwordHash;
    private String passwordSalt;
    private String authProvider; // EMAIL or GOOGLE
    private String createdAt;

    private String resetCode;
    private Long resetExpiresAt;

    private String sessionToken;
    private Long sessionExpiresAt;

    public Student() {
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getPasswordSalt() { return passwordSalt; }
    public void setPasswordSalt(String passwordSalt) { this.passwordSalt = passwordSalt; }

    public String getAuthProvider() { return authProvider; }
    public void setAuthProvider(String authProvider) { this.authProvider = authProvider; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getResetCode() { return resetCode; }
    public void setResetCode(String resetCode) { this.resetCode = resetCode; }

    public Long getResetExpiresAt() { return resetExpiresAt; }
    public void setResetExpiresAt(Long resetExpiresAt) { this.resetExpiresAt = resetExpiresAt; }

    public String getSessionToken() { return sessionToken; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }

    public Long getSessionExpiresAt() { return sessionExpiresAt; }
    public void setSessionExpiresAt(Long sessionExpiresAt) { this.sessionExpiresAt = sessionExpiresAt; }
}
