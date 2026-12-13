package com.onlykicks.storage;

import com.onlykicks.common.AfterCommit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Premestanje slika iz tmp/ u trajnu putanju, po istom obrascu kao mail outbox:
 * zadatak se upise u bazu u istoj transakciji, posle commit-a se odmah pokusa,
 * a ako MinIO nije dostupan, zakazani posao ga ponavlja dok ne uspe.
 */
@Service
public class ImageMoves {

    private static final Logger log = LoggerFactory.getLogger(ImageMoves.class);

    record Move(long id, String tmpKey, String finalKey, Long userId, int attempts) {
    }

    private final JdbcTemplate jdbc;
    private final StorageService storage;

    public ImageMoves(JdbcTemplate jdbc, StorageService storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    /** Poziva se unutar transakcije; premestanje krece tek posle commit-a. */
    public void schedule(String tmpKey, String finalKey, Long userId) {
        // Zakazani posao ga ne dira prvih 30 s, da se ne bi preklopio sa pokusajem odmah posle commit-a
        Long id = jdbc.queryForObject("""
                INSERT INTO image_moves (tmp_key, final_key, user_id, next_attempt_at)
                VALUES (?, ?, ?, now() + interval '30 seconds')
                RETURNING id
                """, Long.class, tmpKey, finalKey, userId);
        Move move = new Move(id, tmpKey, finalKey, userId, 0);
        AfterCommit.run(() -> process(move));
    }

    @Scheduled(fixedDelayString = "${app.storage.move-retry-interval-ms:15000}")
    public void retryPending() {
        List<Move> due = jdbc.query("""
                        UPDATE image_moves SET next_attempt_at = now() + interval '2 minutes'
                        WHERE id IN (SELECT id FROM image_moves WHERE next_attempt_at <= now()
                                     ORDER BY next_attempt_at LIMIT 20 FOR UPDATE SKIP LOCKED)
                        RETURNING id, tmp_key, final_key, user_id, attempts
                        """,
                (rs, i) -> new Move(rs.getLong("id"), rs.getString("tmp_key"), rs.getString("final_key"),
                        (Long) rs.getObject("user_id"), rs.getInt("attempts")));
        for (Move move : due) {
            process(move);
        }
    }

    public List<String> pendingTmpKeys() {
        return jdbc.queryForList("SELECT tmp_key FROM image_moves", String.class);
    }

    private void process(Move move) {
        try {
            if (storage.exists(move.tmpKey())) {
                storage.move(move.tmpKey(), move.finalKey());
            } else if (!storage.exists(move.finalKey())) {
                // Nema ni privremenog ni trajnog fajla; ostaje bez slike, ali bez kljuca koji ne postoji
                log.warn("Image {} is gone, giving up move {}", move.tmpKey(), move.id());
                jdbc.update("DELETE FROM image_moves WHERE id = ?", move.id());
                return;
            }
            if (move.userId() != null) {
                jdbc.update("UPDATE users SET profile_image_key = ? WHERE id = ?", move.finalKey(), move.userId());
            }
            jdbc.update("DELETE FROM image_moves WHERE id = ?", move.id());
            if (move.attempts() > 0) {
                log.info("Image move {} succeeded after {} retries", move.id(), move.attempts());
            }
        } catch (RuntimeException e) {
            long delaySeconds = Math.min(15L * (1L << Math.min(move.attempts(), 4)), 300);
            log.warn("Image move {} failed (attempt {}), retry in {} s: {}", move.id(), move.attempts() + 1,
                    delaySeconds, e.getMessage());
            jdbc.update("""
                    UPDATE image_moves
                    SET attempts = attempts + 1, last_error = ?, next_attempt_at = now() + make_interval(secs => ?)
                    WHERE id = ?
                    """, e.getMessage(), delaySeconds, move.id());
        }
    }
}
