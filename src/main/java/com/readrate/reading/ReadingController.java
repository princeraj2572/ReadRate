package com.readrate.reading;

import java.time.LocalDate;
import java.time.Year;

import com.readrate.account.Reader;
import com.readrate.reading.ReadingService.InvalidDatesException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class ReadingController {

	private final ReadingService readings;

	ReadingController(ReadingService readings) {
		this.readings = readings;
	}

	@GetMapping("/history")
	String history(@AuthenticationPrincipal Reader me, @RequestParam(required = false) @Min(1) @Max(9999) Integer year, Model model) {
		var years = readings.years(me.id());
		int shown = year != null ? year : years.isEmpty() ? Year.now().getValue() : years.get(0);
		model.addAttribute("years", years);
		model.addAttribute("shelf", readings.year(me.id(), shown));
		model.addAttribute("open", readings.open(me.id()));
		return "history";
	}

	@PostMapping("/books/{id}/start")
	String start(@AuthenticationPrincipal Reader me, @PathVariable long id, RedirectAttributes redirect) {
		readings.start(me.id(), id);
		redirect.addFlashAttribute("toast", "Enjoy the book");
		return "redirect:/books/" + id;
	}

	@PostMapping("/books/{id}/finish")
	String finish(@AuthenticationPrincipal Reader me, @PathVariable long id, @RequestParam(required = false) LocalDate finishedOn,
			RedirectAttributes redirect) {
		try {
			readings.finish(me.id(), id, finishedOn == null ? LocalDate.now() : finishedOn);
			redirect.addFlashAttribute("toast", "Added to your history");
		}
		catch (InvalidDatesException e) {
			redirect.addFlashAttribute("toast", e.getMessage());
		}
		return "redirect:/books/" + id;
	}

	@PostMapping("/history/{id}")
	String changeDates(@AuthenticationPrincipal Reader me, @PathVariable long id, @RequestParam(required = false) LocalDate startedOn,
			@RequestParam(required = false) LocalDate finishedOn, RedirectAttributes redirect) {
		try {
			readings.changeDates(me.id(), id, startedOn, finishedOn);
			redirect.addFlashAttribute("toast", "Dates saved");
		}
		catch (InvalidDatesException e) {
			redirect.addFlashAttribute("toast", e.getMessage());
		}
		return finishedOn == null ? "redirect:/history" : "redirect:/history?year=" + finishedOn.getYear();
	}

	@PostMapping("/history/{id}/delete")
	String delete(@AuthenticationPrincipal Reader me, @PathVariable long id, RedirectAttributes redirect) {
		readings.delete(me.id(), id);
		redirect.addFlashAttribute("toast", "Removed from your history");
		return "redirect:/history";
	}
}
