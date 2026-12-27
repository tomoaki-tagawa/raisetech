package com.example.taskboard.card;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.test.util.ReflectionTestUtils;

/**
 * テスト用の Card を作る道具。
 * Card の id と createdAt は、本番では DB が決める（setter もない）ので、テストでは直接入れる。
 */
final class CardFixtures {

	private CardFixtures() {
	}

	// 基本の形：優先度 medium、期限なし、作成日時は固定
	static Card card(long id, String title, String status, int position) {
		return card(id, title, "medium", null, status, position, Instant.parse("2026-12-01T00:00:00Z"));
	}

	static Card card(long id, String title, String priority, LocalDate dueDate, String status, int position,
			Instant createdAt) {
		Card card = new Card(title, null, priority, dueDate, status, position);
		ReflectionTestUtils.setField(card, "id", id);
		ReflectionTestUtils.setField(card, "createdAt", createdAt);
		return card;
	}
}
