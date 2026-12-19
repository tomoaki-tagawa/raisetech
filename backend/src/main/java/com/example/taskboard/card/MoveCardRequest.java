package com.example.taskboard.card;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * カード移動（PATCH /api/cards/{id}/move）で受け取る JSON の形。
 * position は「移動先の列で、そのカードを取り除いたあとに、何番目に入れるか」（0 から数える）。
 */
public record MoveCardRequest(
		@NotNull(message = "移動先の列は必須です")
		@Pattern(regexp = "todo|doing|done", message = "列は todo / doing / done のどれかにしてください")
		String status,

		@NotNull(message = "位置は必須です")
		@Min(value = 0, message = "位置は 0 以上にしてください")
		Integer position) {
}
