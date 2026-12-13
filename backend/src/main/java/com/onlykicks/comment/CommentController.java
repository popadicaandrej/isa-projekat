package com.onlykicks.comment;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import com.onlykicks.security.AuthUser;
import com.onlykicks.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CommentController {

    public record CommentRequest(String text, Long parentId) {
    }

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // Javno; ako je korisnik prijavljen, popunjavaju se canEdit i canDelete
    @GetMapping("/api/sneakers/{sneakerId}/comments")
    public CursorPage<CommentDto> page(@PathVariable long sneakerId,
                                       @RequestParam(required = false) String cursor,
                                       @RequestParam(defaultValue = "10") int limit) {
        return commentService.page(sneakerId, cursor, Sql.clampLimit(limit, 50), CurrentUser.get().orElse(null));
    }

    @PostMapping("/api/sneakers/{sneakerId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto create(@PathVariable long sneakerId, @RequestBody CommentRequest request) {
        return commentService.create(sneakerId, request.text(), request.parentId(), signedIn());
    }

    @PutMapping("/api/comments/{id}")
    public CommentDto update(@PathVariable long id, @RequestBody CommentRequest request) {
        return commentService.update(id, request.text(), signedIn());
    }

    @DeleteMapping("/api/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        commentService.delete(id, signedIn());
    }

    private static AuthUser signedIn() {
        return CurrentUser.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue."));
    }
}
