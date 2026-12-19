package com.example.taskboard.card;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 列の並び替え（POST /api/columns/{status}/sort）で受け取る JSON の形。
 * by は並べ替えの基準：priority（優先度順）/ dueDate（期限順）/ title（タイトル順）/ createdAt（追加順）。
 */
public record SortCardsRequest(
		@NotNull(message = "並び替えの基準は必須です")
		@Pattern(regexp = "priority|dueDate|title|createdAt",
				message = "基準は priority / dueDate / title / createdAt のどれかにしてください")
		String by) {
}
