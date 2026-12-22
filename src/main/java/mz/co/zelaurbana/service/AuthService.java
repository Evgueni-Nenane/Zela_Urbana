package mz.co.zelaurbana.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
            SessionService sessionService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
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

        return sessionService.create(user);
    }

    public void logout(String token) {
        sessionService.invalidate(token);
    }

    public List<Session> activeSessions(User user) {
        return sessionService.activeSessions(user);
    }
}
