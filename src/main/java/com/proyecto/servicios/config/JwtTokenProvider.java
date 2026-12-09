package com.proyecto.servicios.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import com.proyecto.servicios.security.UsuarioPrincipal;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private final SecretKey jwtSecret;
    private final long jwtExpirationInMs;

    public JwtTokenProvider(@Value("${app.jwt.secret}") String secret,
                            @Value("${app.jwt.expiration-ms:1800000}") long jwtExpirationInMs) {
        this.jwtSecret = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        if (jwtExpirationInMs <= 0) {
            throw new IllegalArgumentException("app.jwt.expiration-ms debe ser mayor que cero");
        }
        this.jwtExpirationInMs = jwtExpirationInMs;
    }

    public String generateToken(UsuarioPrincipal principal, UUID sessionId) {
        UserDetails userDetails = principal;
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationInMs);

        return Jwts.builder()
                .setSubject(userDetails.getUsername())
                .claim("rol", userDetails.getAuthorities().stream()
                        .findFirst()
                        .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", ""))
                        .orElse("CLIENTE"))
                .claim("versionToken", principal.getVersionToken())
                .claim("sessionId", sessionId.toString())
                .claim("usuarioId", principal.getUsuarioId())
                .setIssuedAt(new Date())
                .setExpiration(expiryDate)
                .signWith(jwtSecret)
                .compact();
    }

    public String getUsernameFromJWT(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(jwtSecret)
                .build()
                .parseClaimsJws(token)
                .getBody();

        return claims.getSubject();
    }

    public long getVersionTokenFromJWT(String token) {
        Object version = Jwts.parserBuilder()
                .setSigningKey(jwtSecret)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .get("versionToken");
        return version instanceof Number number ? number.longValue() : 0L;
    }

    public UUID getSessionIdFromJWT(String token) {
        String sessionId = Jwts.parserBuilder().setSigningKey(jwtSecret).build()
                .parseClaimsJws(token).getBody().get("sessionId", String.class);
        return UUID.fromString(sessionId);
    }

    public boolean validateToken(String authToken) {
        try {
            Jwts.parserBuilder().setSigningKey(jwtSecret).build().parseClaimsJws(authToken);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
