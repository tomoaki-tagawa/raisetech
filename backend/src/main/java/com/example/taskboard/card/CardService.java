package com.example.taskboard.card;

import java.util.ArrayList;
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

	// カードを1枚削除し、同じ列の残りの順番を詰める。2つを1つの処理にまとめる
	@Transactional
	public void delete(Long id) {
		Card card = cardRepository.findById(id).orElseThrow(() -> new CardNotFoundException(id));
		cardRepository.delete(card);
		cardRepository.closeGap(card.getStatus(), card.getPosition());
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

	// カードを、指定した列の指定した位置へ動かす。
	// 「取り除く → 差し込む → 振り直す」を1つの処理にまとめる（途中で失敗したら全部なかったことになる）
	@Transactional
	public CardResponse move(Long id, MoveCardRequest request) {
		Card card = cardRepository.findById(id).orElseThrow(() -> new CardNotFoundException(id));
		String fromStatus = card.getStatus();
		String toStatus = request.status();

		// 1. 元の列の順番どおりのリストから、動かすカードを取り除く
		List<Card> fromList = new ArrayList<>(cardRepository.findByStatusOrderByPositionAscIdAsc(fromStatus));
		fromList.removeIf(c -> c.getId().equals(card.getId()));

		// 2. 移動先の列の、指定した位置に差し込む（列の枚数より大きければ末尾）
		List<Card> toList = fromStatus.equals(toStatus)
				? fromList
				: new ArrayList<>(cardRepository.findByStatusOrderByPositionAscIdAsc(toStatus));
		toList.add(Math.min(request.position(), toList.size()), card);

		// 3. 移動先と元の列を、0, 1, 2, … と振り直す。変更は、トランザクションの終わりに JPA が保存する
		renumber(toList, toStatus);
		if (!fromStatus.equals(toStatus)) {
			renumber(fromList, fromStatus);
		}
		return CardResponse.from(card);
	}

	private void renumber(List<Card> cards, String status) {
		for (int i = 0; i < cards.size(); i++) {
			cards.get(i).moveTo(status, i);
		}
	}
}
