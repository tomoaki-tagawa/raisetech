package com.example.taskboard.card;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * /api/columns（列そのもの）へのリクエストを受け付ける係。
 */
@RestController
@RequestMapping("/api/columns")
public class ColumnController {

	private final CardService cardService;

	public ColumnController(CardService cardService) {
		this.cardService = cardService;
	}

	// POST /api/columns/todo/sort が来たら、このメソッドが動く。並べ替えたあとの、その列のカードを返す
	@PostMapping("/{status}/sort")
	public CardController.CardListResponse sortColumn(@PathVariable String status,
			@Valid @RequestBody SortCardsRequest request) {
		return new CardController.CardListResponse(cardService.sort(status, request.by()));
	}
}
