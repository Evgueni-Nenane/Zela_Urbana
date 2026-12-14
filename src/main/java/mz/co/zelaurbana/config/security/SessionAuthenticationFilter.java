package mz.co.zelaurbana.config.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.SessionService;

/**
 * Autentica cada requisição a partir do token de sessão persistido na base de
 * dados. Não usa a sessão HTTP do servlet (a aplicação é stateless).
 */
@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final SessionService sessionService;

    public SessionAuthenticationFilter(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = SessionTokenResolver.resolve(request);

            sessionService.validate(token)
                    .filter(SessionAuthenticationFilter::isSessionUsable)
                    .ifPresent(session -> authenticate(request, session));
        }

        filterChain.doFilter(request, response);
    }

    private static boolean isSessionUsable(Session session) {
        return session.getUser() != null && session.getUser().isActive();
    }

    private static void authenticate(HttpServletRequest request, Session session) {
        User user = session.getUser();

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                user,
                null,
                RoleAuthorities.from(user.getRole()));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
