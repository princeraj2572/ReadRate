package com.readrate.book;

/** The size of a book on a shelf, in pixels: thickness shows its pages, height shows its rating. */
public final class Spine {

	private Spine() {
	}

	public static int width(Integer pages) {
		return pages == null ? 28 : Math.min(64, Math.max(22, 14 + pages / 22));
	}

	/** Books without a rating are the shortest. */
	public static int height(Number rating) {
		return rating == null ? 128 : (int) Math.round(128 + rating.doubleValue() * 19);
	}
}
