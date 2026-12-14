package mz.co.zelaurbana.config.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;

/**
 * Extrai o token de sessão da requisição. A ordem de precedência é:
 * header {@code Authorization: Bearer <token>}, header {@code X-Session-Token}
 * e, por último, o cookie {@code SESSION_TOKEN} (usado pelo navegador).
 */
public final class SessionTokenResolver {

    public static final String COOKIE_NAME = "SESSION_TOKEN";
    public static final String HEADER_NAME = "X-Session-Token";

    private static final String BEARER_PREFIX = "Bearer ";

    private SessionTokenResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }

        String headerToken = request.getHeader(HEADER_NAME);
        if (headerToken != null && !headerToken.isBlank()) {
            return headerToken.trim();
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (COOKIE_NAME.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }
}
