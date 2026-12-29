package mz.co.zelaurbana.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
            SessionService sessionService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
        this.auditService = auditService;
    }

    /**
     * Valida as credenciais e cria uma sessão persistida.
     *
     * @throws BadCredentialsException quando o e-mail ou a password são inválidos
     * @throws DisabledException       quando a conta está desativada
     */
    @Transactional
    public Session login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new BadCredentialsException("Credenciais inválidas");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException("Credenciais inválidas");
        }

        if (!user.isActive()) {
            throw new DisabledException("Conta desativada");
        }

        Session session = sessionService.create(user);
        auditService.record(user, AuditAction.USER_LOGIN, "User: " + user.getUserId(),
                "Início de sessão de " + user.fullName());
        return session;
    }

    public void logout(String token) {
        sessionService.invalidate(token);
    }

    public List<Session> activeSessions(User user) {
        return sessionService.activeSessions(user);
    }
}
