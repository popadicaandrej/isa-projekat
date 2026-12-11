package com.onlykicks.mail;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Mejlovi se ne salju u niti zahteva. Upisuju se u tabelu mail_outbox u istoj transakciji
 * kao i promena koja ih izaziva, a salje ih MailOutboxWorker.
 */
@Repository
public class MailOutbox {

    public record PendingMail(long id, String recipient, String subject, String body, int attempts) {
    }

    private final JdbcTemplate jdbc;

    public MailOutbox(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void enqueue(String recipient, String subject, String body) {
        jdbc.update("INSERT INTO mail_outbox (recipient, subject, body) VALUES (?, ?, ?)", recipient, subject, body);
    }

    /**
     * Uzima paket mejlova za slanje i "zakljucava" ih na 5 minuta pomeranjem next_attempt_at.
     * SKIP LOCKED: vise instanci backend-a nikad ne uzme isti mejl.
     * Ako aplikacija padne usred slanja, mejl ce posle 5 minuta ponovo biti na redu.
     */
    public List<PendingMail> claimBatch(int batchSize, int maxAttempts) {
        return jdbc.query("""
                        UPDATE mail_outbox SET next_attempt_at = now() + interval '5 minutes'
                        WHERE id IN (
                            SELECT id FROM mail_outbox
                            WHERE sent_at IS NULL AND attempts < ? AND next_attempt_at <= now()
                            ORDER BY next_attempt_at
                            LIMIT ?
                            FOR UPDATE SKIP LOCKED)
                        RETURNING id, recipient, subject, body, attempts
                        """,
                (rs, i) -> new PendingMail(rs.getLong("id"), rs.getString("recipient"), rs.getString("subject"),
                        rs.getString("body"), rs.getInt("attempts")),
                maxAttempts, batchSize);
    }

    public void markSent(long id) {
        jdbc.update("UPDATE mail_outbox SET sent_at = now(), last_error = NULL WHERE id = ?", id);
    }

    // Eksponencijalno cekanje izmedju pokusaja: 30 s, 60 s, 120 s, ...
    public void markFailed(long id, int attempts, String error) {
        long delaySeconds = 30L * (1L << Math.min(attempts, 10));
        jdbc.update("""
                UPDATE mail_outbox
                SET attempts = attempts + 1, last_error = ?, next_attempt_at = now() + make_interval(secs => ?)
                WHERE id = ?
                """, error, delaySeconds, id);
    }
}
