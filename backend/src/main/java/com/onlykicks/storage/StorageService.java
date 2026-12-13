package com.onlykicks.storage;

import com.onlykicks.common.ApiException;
import com.onlykicks.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    public static final String TMP_PREFIX = "tmp/";
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");
    private static final Pattern TMP_KEY = Pattern.compile("^tmp/[0-9a-f\\-]{36}-[A-Za-z0-9._\\-]{1,80}$");

    private final S3Client s3;
    private final S3Presigner presigner;
    private final AppProperties.Storage props;

    public StorageService(S3Client s3, S3Presigner presigner, AppProperties appProperties) {
        this.s3 = s3;
        this.presigner = presigner;
        this.props = appProperties.storage();
    }

    public UploadUrlResponse createUploadUrl(String contentType, String fileName, long size) {
        if (!IMAGE_TYPES.containsKey(contentType)) {
            throw ApiException.badRequest("Use a JPG, PNG or WebP image.");
        }
        if (size <= 0 || size > props.maxImageSize()) {
            throw ApiException.badRequest("The image is larger than " + props.maxImageSize() / 1024 / 1024 + " MB.");
        }
        String key = TMP_PREFIX + UUID.randomUUID() + "-" + safeFileName(fileName);

        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(props.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength(size)
                .build();
        PutObjectPresignRequest presign = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(props.uploadUrlMinutes()))
                .putObjectRequest(put)
                .build();
        String url = presigner.presignPutObject(presign).url().toString();
        return new UploadUrlResponse(key, url, null);
    }

    /**
     * Proverava da je slika zaista uploadovana u tmp/ i da odgovara ogranicenjima.
     * Vraca ekstenziju fajla (jpg, png, webp).
     */
    public String checkUploadedImage(String key) {
        if (key == null || !TMP_KEY.matcher(key).matches()) {
            throw ApiException.badRequest("Invalid image key.");
        }
        HeadObjectResponse head;
        try {
            head = s3.headObject(HeadObjectRequest.builder().bucket(props.bucket()).key(key).build());
        } catch (NoSuchKeyException e) {
            throw ApiException.badRequest("The uploaded image was not found. Please upload it again.");
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw ApiException.badRequest("The uploaded image was not found. Please upload it again.");
            }
            throw e;
        }
        String ext = IMAGE_TYPES.get(head.contentType());
        if (ext == null) {
            throw ApiException.badRequest("Use a JPG, PNG or WebP image.");
        }
        if (head.contentLength() > props.maxImageSize()) {
            throw ApiException.badRequest("The image is too large.");
        }
        return ext;
    }

    public boolean exists(String key) {
        try {
            s3.headObject(HeadObjectRequest.builder().bucket(props.bucket()).key(key).build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            throw e;
        }
    }

    public List<String> listTmpOlderThan(Instant cutoff) {
        ListObjectsV2Request request = ListObjectsV2Request.builder().bucket(props.bucket()).prefix(TMP_PREFIX).build();
        return s3.listObjectsV2Paginator(request).contents().stream()
                .filter(o -> o.lastModified().isBefore(cutoff))
                .map(S3Object::key)
                .toList();
    }

    // Kopija unutar MinIO-a (slika ne prolazi kroz backend), pa brisanje privremenog objekta
    public void move(String fromKey, String toKey) {
        s3.copyObject(CopyObjectRequest.builder()
                .sourceBucket(props.bucket()).sourceKey(fromKey)
                .destinationBucket(props.bucket()).destinationKey(toKey)
                .build());
        delete(fromKey);
    }

    public void delete(String key) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(props.bucket()).key(key).build());
    }

    @Async("storageExecutor")
    public void deleteAsync(Collection<String> keys) {
        for (String key : keys) {
            try {
                delete(key);
            } catch (RuntimeException e) {
                log.warn("Could not delete object {}: {}", key, e.getMessage());
            }
        }
    }

    public String publicUrl(String key) {
        if (key == null) {
            return null;
        }
        return props.publicUrl() + "/" + props.bucket() + "/" + key;
    }

    private static String safeFileName(String fileName) {
        String name = fileName == null ? "" : fileName.replaceAll("[^A-Za-z0-9._\\-]", "_");
        if (name.length() > 80) {
            name = name.substring(name.length() - 80);
        }
        return name.isBlank() ? "image" : name;
    }
}
