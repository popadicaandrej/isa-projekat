package com.onlykicks.sneaker;

import com.onlykicks.common.AfterCommit;
import com.onlykicks.common.ApiException;
import com.onlykicks.sneaker.SneakerDtos.SizeDto;
import com.onlykicks.sneaker.SneakerDtos.SneakerDetail;
import com.onlykicks.sneaker.SneakerDtos.SneakerRequest;
import com.onlykicks.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SneakerService {

    private static final Logger log = LoggerFactory.getLogger(SneakerService.class);
    private static final int MAX_IMAGES = 10;

    private final SneakerRepository sneakers;
    private final SneakerQueries queries;
    private final StorageService storage;
    private final JdbcTemplate jdbc;

    public SneakerService(SneakerRepository sneakers, SneakerQueries queries, StorageService storage,
                          JdbcTemplate jdbc) {
        this.sneakers = sneakers;
        this.queries = queries;
        this.storage = storage;
        this.jdbc = jdbc;
    }

    /** Patika, velicine i slike se upisuju u jednoj transakciji; slike se premestaju iz tmp/ posle commit-a. */
    @Transactional
    public long create(SneakerRequest request) {
        validate(request);
        for (String key : request.imageKeys()) {
            if (!key.startsWith(StorageService.TMP_PREFIX)) {
                throw ApiException.badRequest("Upload the images first.");
            }
        }

        Sneaker sneaker = new Sneaker();
        sneaker.setName(request.name().trim());
        sneaker.setBrandId(request.brandId());
        sneaker.setCreatedAt(Instant.now());
        sneaker.replaceSizes(toSizes(request.sizes()));
        sneakers.save(sneaker);

        Map<String, String> moves = new LinkedHashMap<>();
        List<String> keys = resolveImageKeys(sneaker.getId(), request.imageKeys(), List.of(), moves);
        sneaker.replaceImageKeys(keys);
        sneakers.flush();

        long id = sneaker.getId();
        AfterCommit.run(() -> moveImages(id, moves));
        return id;
    }

    @Transactional
    public SneakerDetail update(long id, SneakerRequest request) {
        Sneaker sneaker = sneakers.findById(id)
                .orElseThrow(() -> ApiException.notFound("This sneaker no longer exists."));
        if (request.version() == null || request.version() != sneaker.getVersion()) {
            throw conflict(id);
        }
        validate(request);

        List<String> oldKeys = new ArrayList<>(sneaker.getImageKeys());
        Map<String, String> moves = new LinkedHashMap<>();
        List<String> keys = resolveImageKeys(id, request.imageKeys(), oldKeys, moves);
        List<String> removed = oldKeys.stream().filter(k -> !keys.contains(k)).toList();

        sneaker.setName(request.name().trim());
        sneaker.setBrandId(request.brandId());
        sneaker.replaceSizes(toSizes(request.sizes()));
        sneaker.replaceImageKeys(keys);
        sneakers.saveAndFlush(sneaker);

        AfterCommit.run(() -> {
            moveImages(id, moves);
            if (!removed.isEmpty()) {
                storage.deleteAsync(removed);
            }
        });
        return queries.detail(id);
    }

    /** Fizicko brisanje; komentari, velicine i slike u bazi brisu se kaskadno, a fajlovi asinhrono posle commit-a. */
    @Transactional
    public void delete(long id) {
        List<String> imageKeys = jdbc.queryForList(
                "DELETE FROM sneaker_images WHERE sneaker_id = ? RETURNING image_key", String.class, id);
        int deleted = jdbc.update("DELETE FROM sneakers WHERE id = ?", id);
        if (deleted == 0) {
            throw ApiException.notFound("This sneaker no longer exists.");
        }
        if (!imageKeys.isEmpty()) {
            AfterCommit.run(() -> storage.deleteAsync(imageKeys));
        }
    }

    public ApiException conflict(long id) {
        return new ApiException(HttpStatus.CONFLICT, "Someone else changed this sneaker in the meantime.",
                queries.detail(id));
    }

    /**
     * Postojeci kljucevi ove patike ostaju, novi tmp/ kljucevi dobijaju trajnu putanju sneakers/<id>/...
     * Sve drugo se odbija, da admin ne bi mogao da "pozajmi" tudju sliku.
     */
    private List<String> resolveImageKeys(long sneakerId, List<String> requested, List<String> existing,
                                          Map<String, String> moves) {
        List<String> result = new ArrayList<>();
        for (String key : requested) {
            if (key.startsWith(StorageService.TMP_PREFIX)) {
                String ext = storage.checkUploadedImage(key);
                String finalKey = "sneakers/" + sneakerId + "/" + UUID.randomUUID() + "." + ext;
                moves.put(key, finalKey);
                result.add(finalKey);
            } else if (existing.contains(key)) {
                result.add(key);
            } else {
                throw ApiException.badRequest("Unknown image.");
            }
        }
        return result;
    }

    private void moveImages(long sneakerId, Map<String, String> moves) {
        moves.forEach((tmpKey, finalKey) -> {
            try {
                storage.move(tmpKey, finalKey);
            } catch (RuntimeException e) {
                log.warn("Could not move image {} for sneaker {}: {}", tmpKey, sneakerId, e.getMessage());
                jdbc.update("DELETE FROM sneaker_images WHERE sneaker_id = ? AND image_key = ?", sneakerId, finalKey);
            }
        });
    }

    private void validate(SneakerRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw ApiException.badRequest("Enter the sneaker name.");
        }
        if (request.name().trim().length() > 150) {
            throw ApiException.badRequest("The name is too long.");
        }
        if (request.brandId() == null || !exists("SELECT count(*) FROM brands WHERE id = ?", request.brandId())) {
            throw ApiException.badRequest("Choose a brand.");
        }
        if (request.sizes() == null || request.sizes().isEmpty()) {
            throw ApiException.badRequest("Add at least one size.");
        }
        Set<Integer> seen = new HashSet<>();
        for (SizeDto size : request.sizes()) {
            if (size == null || size.size() < 33 || size.size() > 47) {
                throw ApiException.badRequest("Sizes go from EU 33 to EU 47.");
            }
            if (size.quantity() < 0 || size.quantity() > 100_000) {
                throw ApiException.badRequest("Quantity must be between 0 and 100000.");
            }
            if (!seen.add(size.size())) {
                throw ApiException.badRequest("Each size can be listed only once.");
            }
        }
        List<String> keys = request.imageKeys();
        if (keys == null || keys.size() < 2) {
            throw ApiException.badRequest("Add at least two images.");
        }
        if (keys.size() > MAX_IMAGES) {
            throw ApiException.badRequest("Add at most " + MAX_IMAGES + " images.");
        }
        if (keys.stream().anyMatch(k -> k == null || k.isBlank()) || new HashSet<>(keys).size() != keys.size()) {
            throw ApiException.badRequest("Invalid image list.");
        }
    }

    private boolean exists(String sql, Object arg) {
        Integer count = jdbc.queryForObject(sql, Integer.class, arg);
        return count != null && count > 0;
    }

    private static List<SizeStock> toSizes(List<SizeDto> sizes) {
        return sizes.stream().map(s -> new SizeStock(s.size(), s.quantity())).toList();
    }
}
