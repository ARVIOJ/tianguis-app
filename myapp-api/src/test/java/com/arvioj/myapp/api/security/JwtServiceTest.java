package com.arvioj.myapp.api.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lo que se prueba aqui no es el formato del token, es la negativa a
 * arrancar sin un secreto que sirva.
 */
class JwtServiceTest {

    private static final String SECRETO_BUENO = "un-secreto-de-mas-de-32-bytes-para-firmar";

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"corto", "treinta-y-un-bytes-no-alcanzan!"})
    @DisplayName("sin un secreto de 32 bytes la aplicacion no levanta")
    void sinSecretoNoArranca(String secreto) {
        assertThatThrownBy(() -> new JwtService(secreto, 30))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    @DisplayName("con un secreto de 32 bytes o mas, arranca y firma")
    void conSecretoFirmaYValida() {
        JwtService jwt = new JwtService(SECRETO_BUENO, 30);

        String token = jwt.generateAccessToken("ana@example.com");

        assertThat(jwt.extractEmail(token)).isEqualTo("ana@example.com");
        assertThat(jwt.isTokenValid(token, "ana@example.com")).isTrue();
        assertThat(jwt.isTokenValid(token, "otra@example.com")).isFalse();
    }

    @Test
    @DisplayName("un token firmado con otro secreto no pasa")
    void elTokenDeOtroSecretoNoPasa() {
        String tokenAjeno = new JwtService("otro-secreto-igual-de-largo-pero-distinto", 30)
                .generateAccessToken("ana@example.com");

        JwtService mio = new JwtService(SECRETO_BUENO, 30);

        assertThat(mio.isTokenValid(tokenAjeno, "ana@example.com")).isFalse();
    }

    @Test
    @DisplayName("un token ya expirado no pasa")
    void elTokenExpiradoNoPasa() {
        JwtService jwt = new JwtService(SECRETO_BUENO, -1);

        String token = jwt.generateAccessToken("ana@example.com");

        assertThatCode(() -> jwt.isTokenValid(token, "ana@example.com")).doesNotThrowAnyException();
        assertThat(jwt.isTokenValid(token, "ana@example.com")).isFalse();
    }
}
