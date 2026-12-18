package com.radhika.clinic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.radhika.clinic.security.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-characters-long";

    @Test
    void tokenRoundTripReturnsEmail() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.generateToken("a@b.com", "CUSTOMER");
        assertEquals("a@b.com", jwt.extractEmail(token));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.generateToken("a@b.com", "CUSTOMER");
        // Tamper with a character in the middle of the token (signature area)
        char[] chars = token.toCharArray();
        chars[token.length() / 2] = chars[token.length() / 2] == 'A' ? 'B' : 'A';
        assertThrows(JwtException.class, () -> jwt.extractEmail(new String(chars)));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String token = new JwtService("another-secret-that-is-also-32-characters-long!!", 60)
            .generateToken("a@b.com", "ADMIN");
        JwtService jwt = new JwtService(SECRET, 60);
        assertThrows(JwtException.class, () -> jwt.extractEmail(token));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, -1);
        String token = jwt.generateToken("a@b.com", "CUSTOMER");
        assertThrows(JwtException.class, () -> jwt.extractEmail(token));
    }
}
