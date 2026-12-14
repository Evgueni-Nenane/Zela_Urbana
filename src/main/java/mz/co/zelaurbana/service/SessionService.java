package mz.co.zelaurbana.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.repository.SessionRepository;

@Service
public class SessionService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final SessionRepository sessionRepository;
    private final long expirationMinutes;

    public SessionService(SessionRepository sessionRepository,
            @Value("${app.session.expiration-minutes:120}") long expirationMinutes) {
        this.sessionRepository = sessionRepository;
        this.expirationMinutes = expirationMinutes;
    }

    /**
     * Cria e persiste uma nova sessão para o utilizador autenticado.
     */
    @Transactional
    public Session create(User user) {
        LocalDateTime now = LocalDateTime.now();

        // Limpeza oportunista de sessões expiradas.
        sessionRepository.deleteByExpirationTimeBefore(now);

        Session session = new Session();
        session.setToken(newToken());
        session.setStartTime(now);
        session.setExpirationTime(now.plusMinutes(expirationMinutes));
        session.setActive(true);
        session.setUser(user);
        return sessionRepository.save(session);
    }

    /**
     * Valida o token e devolve a sessão ativa. Sessões expiradas são desativadas.
     */
    @Transactional
    public Optional<Session> validate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        Session session = sessionRepository.findByTokenWithUser(token).orElse(null);
        if (session == null || !session.isActive()) {
            return Optional.empty();
        }

        if (session.getExpirationTime().isBefore(LocalDateTime.now())) {
            session.setActive(false);
            return Optional.empty();
        }

        return Optional.of(session);
    }

    @Transactional
    public void invalidate(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        sessionRepository.findByToken(token)
                .ifPresent(session -> session.setActive(false));
    }

    @Transactional(readOnly = true)
    public List<Session> activeSessions(User user) {
        return sessionRepository.findActiveByUser(user);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
