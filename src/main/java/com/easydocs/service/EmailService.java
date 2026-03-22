package com.easydocs.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${easydocs.mail.from}")
    private String from;

    @Value("${easydocs.mail.dev-mode:true}")
    private boolean devMode;

    public void sendVerificationCode(String to, String code) {
        String subject = "EasyDocs — подтверждение email";
        String body = """
                Добро пожаловать в EasyDocs!

                Ваш код подтверждения: %s

                Код действителен 15 минут.
                Если вы не регистрировались, просто проигнорируйте это письмо.
                """.formatted(code);
        send(to, subject, body);
    }

    public void sendPasswordResetCode(String to, String code) {
        String subject = "EasyDocs — сброс пароля";
        String body = """
                Вы запросили сброс пароля в EasyDocs.

                Ваш код: %s

                Код действителен 15 минут.
                Если вы не запрашивали сброс пароля, просто проигнорируйте это письмо.
                """.formatted(code);
        send(to, subject, body);
    }

    private void send(String to, String subject, String body) {
        if (devMode) {
            log.info("=================================================");
            log.info("DEV EMAIL → {}", to);
            log.info("Subject: {}", subject);
            log.info("Body:\n{}", body);
            log.info("=================================================");
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Ошибка отправки письма. Попробуйте позже.");
        }
    }
}
