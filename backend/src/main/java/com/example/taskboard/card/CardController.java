package com.example.taskboard.card;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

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

	// POST /api/cards が来たら、このメソッドが動く。@Valid で、入力のルールを先に検査する
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CardResponse createCard(@Valid @RequestBody CreateCardRequest request) {
		return cardService.create(request);
	}

	// PUT /api/cards/3 が来たら、このメソッドが動く。直したあとのカードを返す
	@PutMapping("/{id}")
	public CardResponse updateCard(@PathVariable Long id, @Valid @RequestBody UpdateCardRequest request) {
		return cardService.update(id, request);
	}

	// DELETE /api/cards/3 が来たら、このメソッドが動く。成功したら 204（返す中身なし）
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteCard(@PathVariable Long id) {
		cardService.delete(id);
	}

	// PATCH /api/cards/3/move が来たら、このメソッドが動く。動かしたカードを返す
	@PatchMapping("/{id}/move")
	public CardResponse moveCard(@PathVariable Long id, @Valid @RequestBody MoveCardRequest request) {
		return cardService.move(id, request);
	}

	// 返す JSON のいちばん外側： { "cards": [ ... ] }
	public record CardListResponse(List<CardResponse> cards) {
	}
}
