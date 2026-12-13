package com.onlykicks.storage;

import com.onlykicks.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Brise slike koje su uploadovane u tmp/, a nikad nisu iskoriscene (registracija ili cuvanje patike
 * nije zavrseno). Pravilo zivotnog ciklusa u MinIO-u radi isto, ali najkrace posle jednog dana.
 */
@Component
public class TmpCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(TmpCleanupJob.class);

    private final StorageService storage;
    private final ImageMoves imageMoves;
    private final Duration maxAge;

    public TmpCleanupJob(StorageService storage, ImageMoves imageMoves, AppProperties props) {
        this.storage = storage;
        this.imageMoves = imageMoves;
        this.maxAge = Duration.ofMinutes(props.storage().tmpMaxAgeMinutes());
    }

    @Scheduled(fixedDelayString = "${app.storage.tmp-cleanup-interval-ms:30000}")
    public void cleanup() {
        try {
            // Slike cije premestanje jos ceka (MinIO je bio pao) ne smeju da se obrisu
            Set<String> pending = new HashSet<>(imageMoves.pendingTmpKeys());
            List<String> old = storage.listTmpOlderThan(Instant.now().minus(maxAge)).stream()
                    .filter(key -> !pending.contains(key))
                    .toList();
            for (String key : old) {
                storage.delete(key);
            }
            if (!old.isEmpty()) {
                log.info("Tmp cleanup: deleted {} unused upload(s) older than {} min", old.size(), maxAge.toMinutes());
            }
        } catch (RuntimeException e) {
            log.warn("Tmp cleanup skipped, storage unavailable: {}", e.getMessage());
        }
    }
}
