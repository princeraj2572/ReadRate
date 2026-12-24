package com.readrate.reading;

import java.time.LocalDate;

import com.readrate.book.Spine;

/** One time a reader read a book. It is still open while {@code finishedOn} is null. */
public record Reading(long id, long bookId, String title, String author, Integer pages, Long coverId, String genre,
		LocalDate startedOn, LocalDate finishedOn, Integer rating) {

	public int spineWidth() {
		return Spine.width(pages);
	}

	public int spineHeight() {
		return Spine.height(rating);
	}
}
