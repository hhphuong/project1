package com.project.app.security;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-for-jwt-at-least-32-characters-long";

    private final JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60_000);

    @Test
    void generateAndParse_shouldRoundTripClaims() {
        String token = provider.generateToken(1L, "sato kenji", Role.MANAGER);

        Optional<UserPrincipal> principal = provider.parse(token);

        assertThat(principal).isPresent();
        assertThat(principal.get().getUserId()).isEqualTo(1L);
        assertThat(principal.get().getUserName()).isEqualTo("sato kenji");
        assertThat(principal.get().getRole()).isEqualTo(Role.MANAGER);
        assertThat(principal.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_MANAGER");
    }

    @Test
    void parse_shouldReturnEmpty_whenSignedWithOtherKey() {
        JwtTokenProvider other = new JwtTokenProvider("another-secret-key-for-jwt-at-least-32-characters", 60_000);
        String token = other.generateToken(1L, "sato kenji", Role.STAFF);

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void parse_shouldReturnEmpty_whenExpired() {
        JwtTokenProvider expired = new JwtTokenProvider(SECRET, -1_000);
        String token = expired.generateToken(1L, "sato kenji", Role.STAFF);

        assertThat(provider.parse(token)).isEmpty();
    }

    @Test
    void parse_shouldReturnEmpty_whenMalformed() {
        assertThat(provider.parse("not-a-jwt")).isEmpty();
        assertThat(provider.parse("")).isEmpty();
    }

    @Test
    void roleFrom_shouldNormalizeLowerCase() {
        assertThat(Role.from("manager")).contains(Role.MANAGER);
        assertThat(Role.from(" Staff ")).contains(Role.STAFF);
        assertThat(Role.from("user")).isEmpty();
        assertThat(Role.from(null)).isEmpty();
    }
}
