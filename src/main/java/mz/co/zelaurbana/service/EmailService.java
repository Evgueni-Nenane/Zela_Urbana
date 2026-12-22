package mz.co.zelaurbana.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void sendVerificationEmail(String to, String code, String expirationTime) throws MessagingException, UnsupportedEncodingException {
        String html = "";
        try {
            html = Files.readString(Path.of("src/main/resources/templates/verification.html"));

        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        html = html.replace("{{verificationCode}}", code);
        html = html.replace("{{expirationMinutes}}", expirationTime);

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        helper.setFrom("noreply.zelaurbana@gmail.com", "Zela Urbana");
        helper.setTo(to);
        helper.setSubject("Código de verificação - Zela Urbana");
        helper.setText(html, true);

        mailSender.send(message);
    }
}
