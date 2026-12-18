package com.example.taskboard.card;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * カードに関する処理を書く場所。
 */
@Service
public class CardService {

	// 列の並び順：未着手 → 作業中 → 完了
	private static final List<String> STATUS_ORDER = List.of("todo", "doing", "done");

	private final CardRepository cardRepository;

	// CardRepository は、Spring Boot が用意して渡してくれる
	public CardService(CardRepository cardRepository) {
		this.cardRepository = cardRepository;
	}

	@Transactional(readOnly = true)
	public List<CardResponse> findAll() {
		return cardRepository.findAll().stream()
				// 1. 列の順に並べる → 2. 同じ列なら position の順 → 3. それも同じなら id の順
				.sorted(Comparator.comparingInt((Card card) -> STATUS_ORDER.indexOf(card.getStatus()))
						.thenComparing(Card::getPosition)
						.thenComparing(Card::getId))
				.map(CardResponse::from)
				.toList();
	}

	// 指定した列の末尾にカードを1枚追加する。「末尾を調べる → 保存」を1つの処理にまとめる
	@Transactional
	public CardResponse create(CreateCardRequest request) {
		// 省略された値は、ここで初期値にする
		String priority = request.priority() != null ? request.priority() : "medium";
		String status = request.status() != null ? request.status() : "todo";

		Card card = new Card(request.title(), request.description(), priority, request.dueDate(),
				status, cardRepository.nextPosition(status));
		return CardResponse.from(cardRepository.saveAndFlush(card));
	}
}
