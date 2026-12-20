package com.example.taskboard.card;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * カード登録（POST /api/cards）で受け取る JSON の形。
 * 入力のルールは、ここに付けたアノテーションで決まる。違反があると Controller の前で 400 になる。
 * priority と status は、省略（null）なら Service が初期値を入れる。
 */
public record CreateCardRequest(
		@NotBlank(message = "タイトルは必須です")
		@Size(max = 50, message = "タイトルは50文字以内にしてください")
		@NoNulChar
		String title,

		@Size(max = 500, message = "説明は500文字以内にしてください")
		@NoNulChar
		String description,

		@Pattern(regexp = "high|medium|low", message = "優先度は high / medium / low のどれかにしてください")
		String priority,

		@DueDateRange
		LocalDate dueDate,

		@Pattern(regexp = "todo|doing|done", message = "列は todo / doing / done のどれかにしてください")
		String status) {
}
