package com.gametime.modules.auth.service;

import com.gametime.config.JwtProperties;
import com.gametime.modules.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/** Emissão e validação dos access tokens. */
@Service
public class JwtService {

    static final String CLAIM_ROLE = "role";
    static final String CLAIM_FAMILY_ID = "familyId";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Emite um token para o usuário. O {@code subject} é o id do usuário, não o e-mail:
     * o e-mail pode mudar, o id não.
     */
    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant expiration = now.plus(tokenValidity());

        return Jwts.builder()
                .subject(user.getId().toString())
                .issuer(properties.issuer())
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim(CLAIM_FAMILY_ID, user.getFamily().getId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Devolve as claims de um token válido, ou {@link Optional#empty()} se o token estiver
     * expirado, adulterado, assinado com outra chave ou emitido por outro issuer.
     */
    public Optional<Claims> parseToken(String token) {
        try {
            return Optional.of(Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(properties.issuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload());
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public UUID extractUserId(Claims claims) {
        return UUID.fromString(claims.getSubject());
    }

    public Duration tokenValidity() {
        return Duration.ofMinutes(properties.expirationMinutes());
    }
}
