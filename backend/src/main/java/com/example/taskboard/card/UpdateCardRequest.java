package com.example.taskboard.card;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * カード編集（PUT /api/cards/{id}）で受け取る JSON の形。
 * 直せるのは4項目だけ。列（status）と位置（position）は持たない（変えるのは移動の仕事）。
 * 登録と違って、priority に初期値はない（全部送る約束）。
 */
public record UpdateCardRequest(
		@NotBlank(message = "タイトルは必須です")
		@Size(max = 50, message = "タイトルは50文字以内にしてください")
		@NoNulChar
		String title,

		@Size(max = 500, message = "説明は500文字以内にしてください")
		@NoNulChar
		String description,

		@NotNull(message = "優先度は必須です")
		@Pattern(regexp = "high|medium|low", message = "優先度は high / medium / low のどれかにしてください")
		String priority,

		@DueDateRange
		LocalDate dueDate) {
}
