package com.onlykicks.comment;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Rekurzivna struktura: svaki komentar sadrzi listu odgovora istog oblika
public record CommentDto(long id, String text, Instant createdAt, Instant editedAt, int depth, Author author,
                         boolean canEdit, boolean canDelete, List<CommentDto> replies) {

    public record Author(long id, String name, String initials, String avatarUrl, boolean admin) {
    }

    public CommentDto {
        replies = replies == null ? new ArrayList<>() : replies;
    }
}
