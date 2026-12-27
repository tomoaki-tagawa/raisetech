package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * /api/cards の受付（CardController）のテスト。
 * 仕事係（CardService）は偽物に置き換えるので、DB も Docker も使わない。
 * 確かめるのは、URL・ステータスコード・JSON の形・入力のルール（400）・例外の変換（404）。
 */
@WebMvcTest(CardController.class)
class CardControllerTest {

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	CardService cardService;

	private static CardResponse response(long id, String title) {
		return new CardResponse(id, title, null, "medium", null, "todo", 0,
				OffsetDateTime.parse("2026-12-20T10:00:00+09:00"));
	}

	private MvcTestResult post(String json) {
		return mvc.post().uri("/api/cards").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult put(String path, String json) {
		return mvc.put().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult patch(String path, String json) {
		return mvc.patch().uri(path).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	@Nested
	@DisplayName("GET /api/cards（読む）")
	class Get {

		@Test
		@DisplayName("200 と { cards: [...] } を返す。日時は日本時間（+09:00）")
		void returnsCards() {
			when(cardService.findAll()).thenReturn(List.of(response(1, "牛乳を買う")));

			assertThat(mvc.get().uri("/api/cards").exchange())
					.hasStatusOk()
					.bodyJson().extractingPath("$.cards[0]").asMap()
					.containsEntry("id", 1)
					.containsEntry("title", "牛乳を買う")
					.containsEntry("status", "todo")
					.containsEntry("createdAt", "2026-12-20T10:00:00+09:00");
		}

		@Test
		@DisplayName("カードが 0 枚なら、空の配列")
		void empty() {
			when(cardService.findAll()).thenReturn(List.of());

			assertThat(mvc.get().uri("/api/cards").exchange())
					.hasStatusOk().bodyJson().extractingPath("$.cards").asArray().isEmpty();
		}
	}

	@Nested
	@DisplayName("POST /api/cards（登録）")
	class Post {

		@Test
		@DisplayName("201 と、作られたカードを返す。受け取った内容は仕事係に渡る")
		void created() {
			when(cardService.create(any(CreateCardRequest.class))).thenReturn(response(5, "レポート"));

			assertThat(post("""
					{"title":"レポート","description":"3ページ","priority":"high","dueDate":"2026-12-25","status":"doing"}"""))
					.hasStatus(201)
					.bodyJson().extractingPath("$.id").isEqualTo(5);

			ArgumentCaptor<CreateCardRequest> captor = ArgumentCaptor.forClass(CreateCardRequest.class);
			verify(cardService).create(captor.capture());
			assertThat(captor.getValue()).isEqualTo(
					new CreateCardRequest("レポート", "3ページ", "high", LocalDate.of(2026, 12, 25), "doing"));
		}

		@Test
		@DisplayName("title だけでも作れる（ほかは省略できる）")
		void onlyTitle() {
			when(cardService.create(any(CreateCardRequest.class))).thenReturn(response(5, "x"));

			assertThat(post("{\"title\":\"x\"}")).hasStatus(201);
		}

		@Test
		@DisplayName("title が空 → 400。errors に項目名（title）とメッセージが入る")
		void blankTitle() {
			assertThat(post("{\"title\":\"\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[?(@.field=='title')].message").asArray().isNotEmpty();
			verifyNoInteractions(cardService);
		}

		@ParameterizedTest(name = "title = {0}")
		@ValueSource(strings = { "   ", "\\t\\n" })
		@DisplayName("title が空白だけ → 400")
		void whitespaceTitle(String title) {
			assertThat(post("{\"title\":\"" + title + "\"}")).hasStatus(400);
			verifyNoInteractions(cardService);
		}

		@Test
		@DisplayName("title が 51 文字 → 400（50 文字までは 201）")
		void titleLength() {
			when(cardService.create(any(CreateCardRequest.class))).thenReturn(response(5, "x"));

			assertThat(post("{\"title\":\"" + "あ".repeat(50) + "\"}")).hasStatus(201);
			assertThat(post("{\"title\":\"" + "あ".repeat(51) + "\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("title");
		}

		@Test
		@DisplayName("description が 501 文字 → 400（description）")
		void descriptionLength() {
			assertThat(post("{\"title\":\"x\",\"description\":\"" + "あ".repeat(501) + "\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("description");
		}

		@Test
		@DisplayName("priority が決まった値以外 → 400（priority）")
		void invalidPriority() {
			assertThat(post("{\"title\":\"x\",\"priority\":\"urgent\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("priority");
		}

		@Test
		@DisplayName("status が決まった値以外 → 400（status）")
		void invalidStatus() {
			assertThat(post("{\"title\":\"x\",\"status\":\"xxx\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("status");
		}

		@Test
		@DisplayName("title・description に NUL 文字 → 400（PostgreSQL が保存できず 500 になっていたもの）")
		void nulCharacter() {
			assertThat(post("{\"title\":\"a\\u0000b\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("title");
			assertThat(post("{\"title\":\"x\",\"description\":\"a\\u0000b\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("description");
			verifyNoInteractions(cardService);
		}

		@ParameterizedTest(name = "dueDate = {0}")
		@ValueSource(strings = { "+999999999-01-01", "-999999999-01-01", "1999-12-31", "2101-01-01" })
		@DisplayName("期限が 2000-01-01〜2100-12-31 の範囲外 → 400（dueDate）")
		void dueDateOutOfRange(String dueDate) {
			assertThat(post("{\"title\":\"x\",\"dueDate\":\"" + dueDate + "\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("dueDate");
		}

		@ParameterizedTest(name = "dueDate = {0}")
		@ValueSource(strings = { "2000-01-01", "2100-12-31", "2026-12-25" })
		@DisplayName("期限が範囲の中（境界を含む）→ 201")
		void dueDateInRange(String dueDate) {
			when(cardService.create(any(CreateCardRequest.class))).thenReturn(response(5, "x"));

			assertThat(post("{\"title\":\"x\",\"dueDate\":\"" + dueDate + "\"}")).hasStatus(201);
		}

		@ParameterizedTest(name = "dueDate = {0}")
		@ValueSource(strings = { "2026-02-30", "2026-13-01", "あした", "2026/12/25" })
		@DisplayName("存在しない日付・形式違い → 400（読み取れませんでした）")
		void invalidDateFormat(String dueDate) {
			assertThat(post("{\"title\":\"x\",\"dueDate\":\"" + dueDate + "\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.message").asString().contains("読み取れませんでした");
		}

		@ParameterizedTest(name = "本文 = {0}")
		@ValueSource(strings = { "{\"title\":", "", "[1,2,3]", "not json" })
		@DisplayName("壊れた JSON・空の本文・配列 → 400（読み取れませんでした）")
		void brokenJson(String body) {
			assertThat(post(body))
					.hasStatus(400)
					.bodyJson().extractingPath("$.message").asString().contains("読み取れませんでした");
			verifyNoInteractions(cardService);
		}

		@Test
		@DisplayName("本文に id や position を付けても、無視される（受け取る項目だけを使う）")
		void ignoresUnknownFields() {
			when(cardService.create(any(CreateCardRequest.class))).thenReturn(response(5, "x"));

			assertThat(post("{\"title\":\"x\",\"id\":1,\"position\":99,\"createdAt\":\"2000-01-01T00:00:00Z\"}"))
					.hasStatus(201);
		}

		@Test
		@DisplayName("Content-Type が JSON でない → 415")
		void unsupportedMediaType() {
			assertThat(mvc.post().uri("/api/cards").contentType(MediaType.TEXT_PLAIN).content("{\"title\":\"x\"}").exchange())
					.hasStatus(415);
			assertThat(mvc.post().uri("/api/cards").contentType(MediaType.APPLICATION_FORM_URLENCODED).content("title=x").exchange())
					.hasStatus(415);
			verifyNoInteractions(cardService);
		}
	}

	@Nested
	@DisplayName("PUT /api/cards/{id}（編集）")
	class Put {

		private static final String VALID = "{\"title\":\"直した\",\"description\":null,\"priority\":\"high\",\"dueDate\":\"2026-12-31\"}";

		@Test
		@DisplayName("200 と、直したカードを返す。id と内容が仕事係に渡る")
		void updated() {
			when(cardService.update(eq(7L), any(UpdateCardRequest.class))).thenReturn(response(7, "直した"));

			assertThat(put("/api/cards/7", VALID)).hasStatusOk().bodyJson().extractingPath("$.title").isEqualTo("直した");

			ArgumentCaptor<UpdateCardRequest> captor = ArgumentCaptor.forClass(UpdateCardRequest.class);
			verify(cardService).update(eq(7L), captor.capture());
			assertThat(captor.getValue()).isEqualTo(new UpdateCardRequest("直した", null, "high", LocalDate.of(2026, 12, 31)));
		}

		@Test
		@DisplayName("カードがなければ 404（仕事係が CardNotFoundException を投げたとき）")
		void notFound() {
			when(cardService.update(eq(99L), any(UpdateCardRequest.class))).thenThrow(new CardNotFoundException(99L));

			assertThat(put("/api/cards/99", VALID))
					.hasStatus(404)
					.bodyJson().extractingPath("$.message").isEqualTo("カードが見つかりません");
		}

		@Test
		@DisplayName("priority が無い・不正、title が空 → 400（編集では priority が必須）")
		void invalid() {
			assertThat(put("/api/cards/7", "{\"title\":\"x\"}")).hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("priority");
			assertThat(put("/api/cards/7", "{\"title\":\"x\",\"priority\":\"urgent\"}")).hasStatus(400);
			assertThat(put("/api/cards/7", "{\"title\":\"\",\"priority\":\"low\"}")).hasStatus(400);
			verifyNoInteractions(cardService);
		}

		@Test
		@DisplayName("NUL 文字・範囲外の期限 → 400")
		void nulAndDueDate() {
			assertThat(put("/api/cards/7", "{\"title\":\"a\\u0000b\",\"priority\":\"low\"}")).hasStatus(400);
			assertThat(put("/api/cards/7", "{\"title\":\"x\",\"priority\":\"low\",\"dueDate\":\"+999999999-01-01\"}"))
					.hasStatus(400)
					.bodyJson().extractingPath("$.errors[0].field").isEqualTo("dueDate");
		}

		@Test
		@DisplayName("id が数字でない → 400（id は数字で指定してください）")
		void idNotNumber() {
			assertThat(put("/api/cards/abc", VALID))
					.hasStatus(400)
					.bodyJson().extractingPath("$.message").isEqualTo("id は数字で指定してください");
		}
	}

	@Nested
	@DisplayName("DELETE /api/cards/{id}（削除）")
	class Delete {

		@Test
		@DisplayName("204（中身なし）")
		void deleted() {
			assertThat(mvc.delete().uri("/api/cards/3").exchange()).hasStatus(204);
			verify(cardService).delete(3L);
		}

		@Test
		@DisplayName("カードがなければ 404")
		void notFound() {
			org.mockito.Mockito.doThrow(new CardNotFoundException(99L)).when(cardService).delete(99L);

			assertThat(mvc.delete().uri("/api/cards/99").exchange()).hasStatus(404);
		}

		@Test
		@DisplayName("id が数字でない・Long の範囲を超える → 400")
		void idNotNumber() {
			assertThat(mvc.delete().uri("/api/cards/abc").exchange()).hasStatus(400);
			assertThat(mvc.delete().uri("/api/cards/999999999999999999999").exchange()).hasStatus(400);
			verifyNoInteractions(cardService);
		}
	}

	@Nested
	@DisplayName("PATCH /api/cards/{id}/move（移動）")
	class Move {

		@Test
		@DisplayName("200 と、動かしたカードを返す。id と移動先が仕事係に渡る")
		void moved() {
			when(cardService.move(eq(2L), any(MoveCardRequest.class))).thenReturn(response(2, "B"));

			assertThat(patch("/api/cards/2/move", "{\"status\":\"doing\",\"position\":1}")).hasStatusOk();

			ArgumentCaptor<MoveCardRequest> captor = ArgumentCaptor.forClass(MoveCardRequest.class);
			verify(cardService).move(eq(2L), captor.capture());
			assertThat(captor.getValue()).isEqualTo(new MoveCardRequest("doing", 1));
		}

		@Test
		@DisplayName("カードがなければ 404")
		void notFound() {
			when(cardService.move(eq(99L), any(MoveCardRequest.class))).thenThrow(new CardNotFoundException(99L));

			assertThat(patch("/api/cards/99/move", "{\"status\":\"todo\",\"position\":0}")).hasStatus(404);
		}

		@ParameterizedTest(name = "本文 = {0}")
		@ValueSource(strings = {
				"{\"status\":\"doing\",\"position\":-1}",
				"{\"status\":\"doing\"}",
				"{\"position\":0}",
				"{\"status\":\"xxx\",\"position\":0}",
				"{\"status\":\"doing\",\"position\":99999999999}" })
		@DisplayName("移動先の列が不正・位置が負・足りない・大きすぎる → 400")
		void invalid(String body) {
			assertThat(patch("/api/cards/2/move", body)).hasStatus(400);
			verifyNoInteractions(cardService);
		}
	}

	@Nested
	@DisplayName("使えない呼び方")
	class NotAllowed {

		@Test
		@DisplayName("URL に合わないメソッド → 405")
		void methodNotAllowed() {
			assertThat(mvc.delete().uri("/api/cards").exchange()).hasStatus(405);
			assertThat(mvc.get().uri("/api/cards/1").exchange()).hasStatus(405);
			assertThat(mvc.post().uri("/api/cards/1/move").contentType(MediaType.APPLICATION_JSON).content("{}").exchange())
					.hasStatus(405);
		}

		@Test
		@DisplayName("405・415・URL なしの 404 も、{ message, errors } の形（Spring Boot 標準の形ではない）")
		void errorBodiesAreUnified() throws Exception {
			assertThat(mvc.delete().uri("/api/cards").exchange())
					.hasStatus(405)
					.bodyJson().extractingPath("$.errors").asArray().isEmpty();
			assertThat(mvc.delete().uri("/api/cards").exchange())
					.bodyJson().extractingPath("$.message").asString().contains("メソッド");
			assertThat(mvc.delete().uri("/api/cards").exchange().getResponse().getHeader("Allow")).contains("POST");

			assertThat(mvc.post().uri("/api/cards").contentType(MediaType.TEXT_PLAIN).content("x").exchange())
					.hasStatus(415)
					.bodyJson().extractingPath("$.message").asString().contains("application/json");

			assertThat(mvc.get().uri("/api/nothing").exchange())
					.hasStatus(404)
					.bodyJson().extractingPath("$.message").isEqualTo("URL が見つかりません");
			assertThat(mvc.get().uri("/api/nothing").exchange().getResponse().getContentAsString())
					.doesNotContain("timestamp").doesNotContain("path");
		}

		@Test
		@DisplayName("存在しない URL → 404")
		void unknownUrl() {
			assertThat(mvc.get().uri("/api/nothing").exchange()).hasStatus(404);
		}
	}
}
