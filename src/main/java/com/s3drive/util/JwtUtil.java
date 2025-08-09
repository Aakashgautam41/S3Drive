package com.s3drive.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Component
@Slf4j
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private Long expiration;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String extractUsername(String token) {
        log.debug("Extracting username from JWT token");
        try {
            String username = extractClaim(token, Claims::getSubject);
            log.debug("Username extracted successfully: {}", username);
            return username;
        } catch (Exception e) {
            log.error("Error extracting username from JWT token", e);
            throw e;
        }
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            log.error("Error extracting claims from JWT token", e);
            throw e;
        }
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public String generateToken(String username) {
        log.debug("Generating JWT token for username: {}", username);
        try {
            Map<String, Object> claims = new HashMap<>();
            String token = createToken(claims, username);
            log.debug("JWT token generated successfully for username: {}", username);
            return token;
        } catch (Exception e) {
            log.error("Error generating JWT token for username: {}", username, e);
            throw e;
        }
    }

    private String createToken(Map<String, Object> claims, String subject) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .compact();
    }

    public Boolean validateToken(String token, String username) {
        log.debug("Validating JWT token for username: {}", username);
        try {
            final String extractedUsername = extractUsername(token);
            boolean isValid = username.equals(extractedUsername) && !isTokenExpired(token);
            log.debug("JWT token validation result: {} for username: {}", isValid, username);
            return isValid;
        } catch (Exception e) {
            log.error("Error validating JWT token for username: {}", username, e);
            return false;
        }
    }
}
