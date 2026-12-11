package com.onlykicks.mail;

import com.onlykicks.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MailOutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(MailOutboxWorker.class);

    private final MailOutbox outbox;
    private final JavaMailSender mailSender;
    private final AppProperties.Mail props;

    public MailOutboxWorker(MailOutbox outbox, JavaMailSender mailSender, AppProperties appProperties) {
        this.outbox = outbox;
        this.mailSender = mailSender;
        this.props = appProperties.mail();
    }

    // Radi na scheduler pool-u (spring.task.scheduling), ne na nitima koje obradjuju HTTP zahteve
    @Scheduled(fixedDelayString = "${app.mail.poll-interval-ms:2000}")
    public void sendPending() {
        List<MailOutbox.PendingMail> batch = outbox.claimBatch(props.batchSize(), props.maxAttempts());
        for (MailOutbox.PendingMail mail : batch) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(props.from());
                message.setTo(mail.recipient());
                message.setSubject(mail.subject());
                message.setText(mail.body());
                mailSender.send(message);
                outbox.markSent(mail.id());
            } catch (RuntimeException e) {
                log.warn("Sending mail {} failed (attempt {}): {}", mail.id(), mail.attempts() + 1, e.getMessage());
                outbox.markFailed(mail.id(), mail.attempts(), e.getMessage());
            }
        }
        if (!batch.isEmpty()) {
            log.info("Mail outbox: processed {} message(s)", batch.size());
        }
    }
}
