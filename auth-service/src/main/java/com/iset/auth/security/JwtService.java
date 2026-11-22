package com.iset.auth.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.iset.auth.entity.Association;
import com.iset.auth.entity.User;
import com.iset.auth.enums.VerificationStatus;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final byte[] secretBytes;
    private final long expirationSeconds;
    private final ObjectMapper objectMapper;

    public JwtService(String secret, long expirationSeconds) {
        this(secret, expirationSeconds, new ObjectMapper());
    }

    @Autowired
    public JwtService(
            @Value("${resqlink.jwt.secret:ResQLinkSprint3SuperSecretJwtKeyForHs256Signing2026!}")
            String secret,
            @Value("${resqlink.jwt.expiration-seconds:86400}")
            long expirationSeconds,
            ObjectMapper objectMapper) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret must not be blank");
        }
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
        this.objectMapper = objectMapper;
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    public String generateToken(User user) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("User and user ID are required to issue a token");
        }

        long issuedAt = Instant.now().getEpochSecond();
        long expiresAt = issuedAt + expirationSeconds;

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Association association = user.getAssociation();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.getId().toString());
        claims.put("email", user.getEmail());
        claims.put("fullName", user.getFullName());
        claims.put("role", user.getRole().name());
        claims.put("status", user.getAccountStatus().name());
        claims.put("associationId",
                association != null && association.getId() != null ? association.getId().toString() : null);
        claims.put("associationName", association != null ? association.getName() : null);
        claims.put("associationVerified",
                association != null && association.getVerificationStatus() == VerificationStatus.APPROVED);
        claims.put("iat", issuedAt);
        claims.put("exp", expiresAt);

        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(claims);
        String signingInput = encodedHeader + "." + encodedPayload;
        String encodedSignature = URL_ENCODER.encodeToString(sign(signingInput));
        return signingInput + "." + encodedSignature;
    }

    public AuthenticatedUser parseToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token is missing");
        }

        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
            throw new IllegalArgumentException("Malformed JWT token");
        }

        Map<String, Object> header = decodeJson(parts[0]);
        if (!"HS256".equals(header.get("alg"))) {
            throw new IllegalArgumentException("Unsupported JWT algorithm");
        }

        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSignature = sign(signingInput);
        byte[] actualSignature;
        try {
            actualSignature = URL_DECODER.decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid JWT signature encoding", ex);
        }

        if (!MessageDigest.isEqual(expectedSignature, actualSignature)) {
            throw new IllegalArgumentException("Invalid JWT signature");
        }

        Map<String, Object> claims = decodeJson(parts[1]);
        Object expValue = claims.get("exp");
        if (!(expValue instanceof Number expNumber)) {
            throw new IllegalArgumentException("JWT expiration claim is missing");
        }
        long now = Instant.now().getEpochSecond();
        if (now >= expNumber.longValue()) {
            throw new IllegalArgumentException("JWT token has expired");
        }

        String sub = asString(claims.get("sub"));
        String role = asString(claims.get("role"));
        if (sub == null || sub.isBlank() || role == null || role.isBlank()) {
            throw new IllegalArgumentException("JWT subject or role claim is missing");
        }

        UUID userId = UUID.fromString(sub);
        String associationIdRaw = asString(claims.get("associationId"));
        UUID associationId = associationIdRaw == null || associationIdRaw.isBlank()
                ? null
                : UUID.fromString(associationIdRaw);
        boolean associationVerified = Boolean.TRUE.equals(claims.get("associationVerified"));

        return new AuthenticatedUser(
                userId,
                asString(claims.get("email")),
                asString(claims.get("fullName")),
                role,
                asString(claims.get("status")),
                associationId,
                asString(claims.get("associationName")),
                associationVerified);
    }

    private String encodeJson(Map<String, Object> value) {
        String json = objectMapper.writeValueAsString(value);
        return URL_ENCODER.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, Object> decodeJson(String encoded) {
        try {
            byte[] decoded = URL_DECODER.decode(encoded);
            return objectMapper.readValue(decoded, MAP_TYPE);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Invalid JWT JSON segment", ex);
        }
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to compute HS256 JWT signature", ex);
        }
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
