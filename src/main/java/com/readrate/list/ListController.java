package com.readrate.list;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.readrate.account.Reader;
import com.readrate.book.Book;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class ListController {

	private static final int MAX_NAME = 80;

	private final ListService lists;

	ListController(ListService lists) {
		this.lists = lists;
	}

	@GetMapping("/lists")
	String all(@AuthenticationPrincipal Reader me, Model model) {
		// shortcut: one query per list, fetch them together if readers start keeping hundreds of lists
		Map<ReadingList, List<Book>> shelves = new LinkedHashMap<>();
		lists.of(me.id()).forEach(list -> shelves.put(list, lists.books(list.id())));
		model.addAttribute("shelves", shelves);
		return "lists";
	}

	@GetMapping("/lists/{id:\\d+}")
	String show(@AuthenticationPrincipal Reader me, @PathVariable long id, Model model) {
		var list = lists.visible(me == null ? null : me.id(), id);
		model.addAttribute("list", list);
		model.addAttribute("books", lists.books(id));
		model.addAttribute("mine", me != null && me.id() == list.readerId());
		return "list";
	}

	@PostMapping("/lists")
	String create(@AuthenticationPrincipal Reader me, @RequestParam String name, @RequestParam(required = false) Long bookId,
			RedirectAttributes redirect) {
		var error = check(name);
		if (error == null) {
			try {
				var id = lists.create(me.id(), name.strip());
				if (bookId != null) {
					lists.add(me.id(), id, bookId);
				}
				redirect.addFlashAttribute("toast", "List created");
				return bookId == null ? "redirect:/lists/" + id : "redirect:/books/" + bookId;
			}
			catch (DuplicateKeyException e) {
				error = "You already have a list with that name.";
			}
		}
		redirect.addFlashAttribute("toast", error);
		return bookId == null ? "redirect:/lists" : "redirect:/books/" + bookId;
	}

	@PostMapping("/lists/{id}")
	String change(@AuthenticationPrincipal Reader me, @PathVariable long id, @RequestParam(defaultValue = "Want to read") String name,
			@RequestParam(defaultValue = "false") boolean isPublic, RedirectAttributes redirect) {
		var message = check(name);
		if (message == null) {
			try {
				lists.change(me.id(), id, name.strip(), isPublic);
				message = "List saved";
			}
			catch (DuplicateKeyException e) {
				message = "You already have a list with that name.";
			}
		}
		redirect.addFlashAttribute("toast", message);
		return "redirect:/lists/" + id;
	}

	@PostMapping("/lists/{id}/delete")
	String delete(@AuthenticationPrincipal Reader me, @PathVariable long id, RedirectAttributes redirect) {
		lists.delete(me.id(), id);
		redirect.addFlashAttribute("toast", "List deleted");
		return "redirect:/lists";
	}

	@PostMapping("/lists/{id}/books")
	String add(@AuthenticationPrincipal Reader me, @PathVariable long id, @RequestParam long bookId, RedirectAttributes redirect) {
		lists.add(me.id(), id, bookId);
		redirect.addFlashAttribute("toast", "Added to your list");
		return "redirect:/books/" + bookId;
	}

	@PostMapping("/lists/{id}/books/{bookId}/delete")
	String remove(@AuthenticationPrincipal Reader me, @PathVariable long id, @PathVariable long bookId,
			@RequestParam(defaultValue = "false") boolean stay, RedirectAttributes redirect) {
		lists.remove(me.id(), id, bookId);
		redirect.addFlashAttribute("toast", "Removed from your list");
		return stay ? "redirect:/lists/" + id : "redirect:/books/" + bookId;
	}

	private static String check(String name) {
		if (name.isBlank()) {
			return "Give the list a name.";
		}
		return name.strip().length() > MAX_NAME ? "Use at most 80 characters for the name." : null;
	}
}
