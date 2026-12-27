package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * 想定外の失敗（バグや DB の障害など）が起きたときの、エラーの返し方のテスト。
 * 「500 でも、決まった形で返す」「内部の情報（SQL・例外の文言）は、外に出さない」を確かめる。
 */
@WebMvcTest(CardController.class)
class ApiExceptionHandlerTest {

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	CardService cardService;

	@Test
	@DisplayName("想定外の例外 → 500。本文は固定の日本語で、例外の中身（SQL など）を含まない")
	void unexpectedExceptionIs500WithoutDetails() throws Exception {
		when(cardService.findAll()).thenThrow(new IllegalStateException("boom: select * from cards password=secret"));

		var result = mvc.get().uri("/api/cards").exchange();

		assertThat(result).hasStatus(500);
		assertThat(result).bodyJson().extractingPath("$.message").isEqualTo("サーバーでエラーが起きました");
		assertThat(result).bodyJson().extractingPath("$.errors").asArray().isEmpty();
		assertThat(result.getResponse().getContentAsString()).doesNotContain("boom").doesNotContain("secret")
				.doesNotContain("IllegalStateException");
	}
}
