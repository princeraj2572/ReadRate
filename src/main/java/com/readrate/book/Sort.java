package com.readrate.book;

public enum Sort {

	POPULAR("Most rated", "b.rating_count DESC, b.score DESC, b.id"),
	TOP("Highest rated", "b.score DESC, b.id"),
	NEWEST("Newest first", "b.published_year DESC, b.id"),
	TITLE("Title A to Z", "b.title, b.id");

	public final String label;
	final String sql;

	Sort(String label, String sql) {
		this.label = label;
		this.sql = sql;
	}
}
