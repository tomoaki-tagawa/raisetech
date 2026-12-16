package com.example.taskboard.card;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * API が返す、カード1枚の形。ここに並べた項目が、そのまま JSON の項目になる。
 */
public record CardResponse(
		Long id,
		String title,
		String description,
		String priority,
		LocalDate dueDate,
		String status,
		Integer position,
		OffsetDateTime createdAt) {

	private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");

	// DB から取った Card を、返す形に詰め替える
	public static CardResponse from(Card card) {
		return new CardResponse(
				card.getId(),
				card.getTitle(),
				card.getDescription(),
				card.getPriority(),
				card.getDueDate(),
				card.getStatus(),
				card.getPosition(),
				// 日本時間（+09:00）にして、秒より細かい部分は落とす
				card.getCreatedAt().truncatedTo(ChronoUnit.SECONDS).atZone(JAPAN).toOffsetDateTime());
	}
}
