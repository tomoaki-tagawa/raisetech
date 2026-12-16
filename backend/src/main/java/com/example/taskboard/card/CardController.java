package com.example.taskboard.card;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /api/cards へのリクエストを受け付ける係。
 */
@RestController
@RequestMapping("/api/cards")
public class CardController {

	private final CardService cardService;

	public CardController(CardService cardService) {
		this.cardService = cardService;
	}

	// GET /api/cards が来たら、このメソッドが動く
	@GetMapping
	public CardListResponse getCards() {
		return new CardListResponse(cardService.findAll());
	}

	// 返す JSON のいちばん外側： { "cards": [ ... ] }
	public record CardListResponse(List<CardResponse> cards) {
	}
}
