package com.senac.viajaapi;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {
    private final UserRepository users;
    public JwtService(UserRepository users){this.users=users;}

    @Value("${viaja.jwt.secret:}")
    private String secretKey;

    @Value("${viaja.jwt.expiration:86400000}")
    private long expiration;

    private SecretKey getSignInKey() {
        if(secretKey.isBlank() || secretKey.equals("viaja-secreto-do-projeto-integrador-4-semestre-2026") || secretKey.getBytes(StandardCharsets.UTF_8).length<32)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"JWT signing key not configured");
        return Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        SecretKey key = getSignInKey();
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public String generateToken(UserDetails userDetails) {
        return generateToken(new HashMap<>(), userDetails);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        SecretKey key = getSignInKey();
        Date now = new Date(System.currentTimeMillis());
        extraClaims = new HashMap<>(extraClaims);
        extraClaims.put("sv",users.findByEmail(userDetails.getUsername()).orElseThrow().getSessionVersion());
        return Jwts.builder()
                .addClaims(extraClaims)
                .subject(userDetails.getUsername())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiration))
                .signWith(key)
                .compact();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token) &&
            users.findByEmail(username).map(user -> {Object version=extractAllClaims(token).get("sv"); return (version instanceof Number number ? number.longValue() : 0L)==user.getSessionVersion();}).orElse(false);
    }
}
