package mz.co.zelaurbana.service;

import jakarta.mail.MessagingException;
import mz.co.zelaurbana.entity.Recover;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.DeadlineExpiredException;
import mz.co.zelaurbana.repository.RecoverRepository;
import mz.co.zelaurbana.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class RecoverService {

    private final UserRepository userRepository;
    private final RecoverRepository recoverRepository;
    private final EmailService emailService;
    private final HmacService hmacService;

    public RecoverService(UserRepository userRepository, RecoverRepository recoverRepository, EmailService emailService, HmacService hmacService) {
        this.userRepository = userRepository;
        this.recoverRepository = recoverRepository;
        this.emailService = emailService;
        this.hmacService = hmacService;
    }

    public String recoverAcess(String email) throws Exception {
        if (email == null || email.isBlank()) {
            throw new BadCredentialsException("Credenciais inválidas");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));


        Recover recover = new Recover();
        recover.setUser(user);
        String generatedCode = generateRecoverCode();
        recover.setGeneratedCode(hmacService.generateHash(generatedCode));
        LocalDateTime time = LocalDateTime.now();

        long EXPIRATION_TIME = 10;
        recover.setExpiresIn(time.plusMinutes(EXPIRATION_TIME));

        recoverRepository.save(recover);

        try {
            emailService.sendVerificationEmail(user.getEmail(), generatedCode, String.valueOf(EXPIRATION_TIME));
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }

        return normalizedEmail;
    }

    public Recover validateCode(String email, String code) throws Exception     {
        if (email == null || email.isBlank() || code == null || code.isBlank()) {
            throw new BadCredentialsException("Dados inválidos");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));

        Recover recoverVerify = recoverRepository.findByUser_UserIdAndGeneratedCode(user.getUserId(), hmacService.generateHash(code))
                .orElseThrow(() -> new BadCredentialsException("Código inválido ou sem utilizador em pedido de recuperação"));

        LocalDateTime now = LocalDateTime.now();

        if (now.isAfter(recoverVerify.getExpiresIn())) {
            throw new DeadlineExpiredException("O prazo expirou");
        }
        return recoverVerify;
    }

    public String generateRecoverCode() {
        SecureRandom random = new SecureRandom();
        return String.format("%06d", random.nextInt(1000000));
    }
}
