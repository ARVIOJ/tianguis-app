package com.arvioj.myapp.api.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.function.Function;

@Component
public class JwtService {

    /** HS256 firma con 256 bits: una llave mas corta no es una llave. */
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long accessExpirationMinutes;

    /**
     * La llave se arma una sola vez, al arrancar, y si el secreto no sirve
     * la aplicacion no levanta.
     *
     * Es a proposito que falle aqui y no en el primer login: un secreto
     * invalido descubierto al arrancar es una linea en el log del
     * despliegue, y descubierto en el primer login es un token que se
     * firmo con lo que hubiera.
     *
     * `app.jwt.secret` sale de JWT_SECRET y no tiene valor por omision
     * fuera del perfil `local` (ver application-local.yml), asi que si
     * falta la variable Spring ni llega a este constructor: revienta antes
     * al no poder resolver el placeholder. Lo de aqui cubre el otro caso,
     * el de una variable puesta pero vacia o demasiado corta.
     */
    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-expiration-minutes}") long accessExpirationMinutes) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET invalido: se necesitan al menos " + MIN_SECRET_BYTES
                            + " bytes para firmar con HS256 y llegaron " + bytes.length + ". "
                            + "Define JWT_SECRET en el entorno (docker-compose ya trae uno para local) "
                            + "o arranca con el perfil 'local'.");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessExpirationMinutes = accessExpirationMinutes;
    }

    private SecretKey key() {
        return key;
    }

    public String generateAccessToken(String email) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessExpirationMinutes * 60_000);
        return Jwts.builder()
                .subject(email)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key())
                .compact();
    }

    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public boolean isTokenValid(String token, String expectedEmail) {
        try {
            String email = extractEmail(token);
            Date expiration = extractClaim(token, Claims::getExpiration);
            return email.equals(expectedEmail) && expiration.after(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    private <T> T extractClaim(String token, Function<Claims, T> resolver) {
        Claims claims = Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
        return resolver.apply(claims);
    }
}
