package com.readrate.review;

import java.time.LocalDateTime;

public record Review(long bookId, String username, int rating, String body, LocalDateTime updatedAt) {
}
