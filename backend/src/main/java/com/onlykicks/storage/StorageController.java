package com.onlykicks.storage;

import com.onlykicks.common.ApiException;
import com.onlykicks.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/storage")
public class StorageController {

    private final StorageService storageService;

    public StorageController(StorageService storageService) {
        this.storageService = storageService;
    }

    public record UploadUrlRequest(
            @NotNull @Pattern(regexp = "avatar|sneaker", message = "Unknown upload purpose.") String purpose,
            @NotBlank(message = "Content type is required.") String contentType,
            String fileName,
            @NotNull(message = "File size is required.") Long size) {
    }

    // Avatar je javan (registracija), slike patika samo za admina
    @PostMapping("/upload-url")
    public UploadUrlResponse uploadUrl(@Valid @RequestBody UploadUrlRequest request) {
        if (request.purpose().equals("sneaker")) {
            if (CurrentUser.get().isEmpty()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
            }
            if (!CurrentUser.isAdmin()) {
                throw ApiException.forbidden("You don't have permission for this action.");
            }
        }
        return storageService.createUploadUrl(request.contentType(), request.fileName(), request.size());
    }
}
