package inha.gdgoc.domain.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MailService {

    @Value("${spring.mail.username}")
    private String sender;

    @Autowired(required = false)
    private final JavaMailSender mailSender;

    public void sendPlainMail(String toEmail, String subject, String text) {
        sendPlainMail(toEmail, subject, text, sender);
    }

    public void sendPlainMail(String toEmail, String subject, String text, String from) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(from);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }
}
