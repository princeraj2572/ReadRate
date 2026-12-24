package com.readrate.review;

import java.time.LocalDateTime;

public record Review(long bookId, String bookTitle, String username, int rating, String body, LocalDateTime updatedAt) {
}
