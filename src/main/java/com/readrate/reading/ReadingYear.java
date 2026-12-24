package com.readrate.reading;

import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Everything a reader finished in one year, oldest first. */
public record ReadingYear(int year, List<Reading> readings) {

	public int pages() {
		return readings.stream().map(Reading::pages).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
	}

	public Double averageRating() {
		var average = readings.stream().map(Reading::rating).filter(Objects::nonNull).mapToInt(Integer::intValue).average();
		return average.isPresent() ? average.getAsDouble() : null;
	}

	/** January to December, or to the current month in the current year. Months without a book are included. */
	public Map<Month, List<Reading>> months() {
		var last = year == Year.now().getValue() ? YearMonth.now().getMonth() : Month.DECEMBER;
		var months = new EnumMap<Month, List<Reading>>(Month.class);
		for (var month : Month.values()) {
			var finished = readings.stream().filter(r -> r.finishedOn().getMonth() == month).toList();
			if (month.compareTo(last) <= 0 || !finished.isEmpty()) {
				months.put(month, finished);
			}
		}
		return months;
	}
}
