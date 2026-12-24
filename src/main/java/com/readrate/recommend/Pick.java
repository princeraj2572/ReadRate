package com.readrate.recommend;

import com.readrate.book.Book;

/** A recommended book, and why. */
public record Pick(Book book, String reason) {
}
