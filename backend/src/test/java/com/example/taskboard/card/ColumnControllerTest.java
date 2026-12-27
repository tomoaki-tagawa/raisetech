package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * /api/columns/{status}/sort の受付（ColumnController）のテスト。仕事係は偽物。
 */
@WebMvcTest(ColumnController.class)
class ColumnControllerTest {

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	CardService cardService;

	private MvcTestResult sort(String status, String json) {
		return mvc.post().uri("/api/columns/{status}/sort", status).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	@Test
	@DisplayName("200 と { cards: [...] }（並べ替えたあとのその列のカード）を返す。列と基準が仕事係に渡る")
	void sorted() {
		when(cardService.sort("doing", "priority")).thenReturn(List.of(
				new CardResponse(2L, "高", null, "high", null, "doing", 0, OffsetDateTime.parse("2026-12-20T10:00:00+09:00")),
				new CardResponse(1L, "低", null, "low", null, "doing", 1, OffsetDateTime.parse("2026-12-20T10:00:00+09:00"))));

		assertThat(sort("doing", "{\"by\":\"priority\"}"))
				.hasStatusOk()
				.bodyJson().extractingPath("$.cards[*].title").asArray().containsExactly("高", "低");
		verify(cardService).sort("doing", "priority");
	}

	@ParameterizedTest(name = "by = {0}")
	@ValueSource(strings = { "priority", "dueDate", "title", "createdAt" })
	@DisplayName("4 つの基準は、どれも受け付ける")
	void allKeys(String by) {
		when(cardService.sort("todo", by)).thenReturn(List.of());

		assertThat(sort("todo", "{\"by\":\"" + by + "\"}")).hasStatusOk();
	}

	@ParameterizedTest(name = "本文 = {0}")
	@ValueSource(strings = { "{\"by\":\"x\"}", "{}", "{\"by\":null}", "{\"by\":\"TITLE\"}", "{\"by\":", "" })
	@DisplayName("基準が不正・なし・壊れた JSON → 400")
	void invalidBody(String body) {
		assertThat(sort("doing", body)).hasStatus(400);
		verifyNoInteractions(cardService);
	}

	@Test
	@DisplayName("基準が足りないとき、errors の項目名は by")
	void missingByField() {
		assertThat(sort("doing", "{}"))
				.hasStatus(400)
				.bodyJson().extractingPath("$.errors[0].field").isEqualTo("by");
	}

	@Test
	@DisplayName("列の名前が不正 → 400（仕事係が InvalidColumnException を投げたとき）")
	void invalidColumn() {
		when(cardService.sort("xxx", "title")).thenThrow(new InvalidColumnException("xxx"));

		assertThat(sort("xxx", "{\"by\":\"title\"}"))
				.hasStatus(400)
				.bodyJson().extractingPath("$.message").isEqualTo("列は todo / doing / done のどれかにしてください");
	}

	@Test
	@DisplayName("POST 以外は使えない → 405")
	void methodNotAllowed() {
		assertThat(mvc.get().uri("/api/columns/doing/sort").exchange()).hasStatus(405);
		assertThat(mvc.put().uri("/api/columns/doing/sort").contentType(MediaType.APPLICATION_JSON).content("{}").exchange())
				.hasStatus(405);
		verify(cardService, org.mockito.Mockito.never()).sort(anyString(), anyString());
	}
}
