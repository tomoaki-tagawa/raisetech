package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.taskboard.PostgresTestContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * API から DB までを全部つないだテスト（本物の PostgreSQL）。
 * 登録 → 一覧 → 編集 → 移動 → 並び替え → 削除 の一連の流れを、実際の使い方どおりに確かめる。
 * 本番と同じく、リクエストごとに別のトランザクションで動かす（テスト全体を 1 つのトランザクションにすると、
 * 更新後も古い値が読めてしまい、本番と違う動きになる）。代わりに、テストの前にテーブルを空にする。
 * 使うのはテスト専用のコンテナだけで、あなたの本物の DB には触れない。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
class CardApiIT {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	CardRepository repository;

	@org.junit.jupiter.api.BeforeEach
	void cleanTable() {
		repository.deleteAllInBatch();
	}

	private final JsonMapper json = JsonMapper.builder().build();

	private MvcTestResult send(org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder b, String body) {
		return b.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private JsonNode body(MvcTestResult result) throws Exception {
		return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
	}

	private long create(String title, String status) throws Exception {
		MvcTestResult r = send(mvc.post().uri("/api/cards"), "{\"title\":\"" + title + "\",\"status\":\"" + status + "\"}");
		assertThat(r).hasStatus(201);
		return body(r).get("id").asLong();
	}

	// 指定した列のカードを、画面と同じ順で取り出す：「タイトル:position」の一覧
	private List<String> column(String status) throws Exception {
		JsonNode cards = body(mvc.get().uri("/api/cards").exchange()).get("cards");
		java.util.ArrayList<String> out = new java.util.ArrayList<>();
		for (JsonNode c : cards) {
			if (status.equals(c.get("status").asText())) {
				out.add(c.get("title").asText() + ":" + c.get("position").asInt());
			}
		}
		return out;
	}

	@Test
	@DisplayName("一連の流れ：登録 → 編集 → 移動 → 並び替え → 削除。position は、いつも 0,1,2… の連番")
	void fullFlow() throws Exception {
		long a = create("A", "todo");
		long b = create("B", "todo");
		long c = create("C", "todo");
		assertThat(column("todo")).containsExactly("A:0", "B:1", "C:2");

		// 編集：タイトルと優先度だけ変わり、列と位置は変わらない
		MvcTestResult edited = send(mvc.put().uri("/api/cards/" + b),
				"{\"title\":\"B直した\",\"description\":\"メモ\",\"priority\":\"high\",\"dueDate\":\"2026-12-31\"}");
		assertThat(edited).hasStatusOk();
		assertThat(body(edited).get("status").asText()).isEqualTo("todo");
		assertThat(column("todo")).containsExactly("A:0", "B直した:1", "C:2");

		// 移動：C を doing の先頭へ → 元の列は詰まり、移動先は連番
		long d = create("D", "doing");
		assertThat(send(mvc.patch().uri("/api/cards/" + c + "/move"), "{\"status\":\"doing\",\"position\":0}")).hasStatusOk();
		assertThat(column("todo")).containsExactly("A:0", "B直した:1");
		assertThat(column("doing")).containsExactly("C:0", "D:1");

		// 並び替え：todo をタイトル順に → A, B直した（優先度は B が high）
		assertThat(send(mvc.post().uri("/api/columns/todo/sort"), "{\"by\":\"priority\"}")).hasStatusOk();
		assertThat(column("todo")).containsExactly("B直した:0", "A:1");

		// 削除：真ん中を消すと詰まる
		assertThat(mvc.delete().uri("/api/cards/" + b).exchange()).hasStatus(204);
		assertThat(column("todo")).containsExactly("A:0");
		assertThat(mvc.delete().uri("/api/cards/" + d).exchange()).hasStatus(204);
		assertThat(column("doing")).containsExactly("C:0");
	}

	@Test
	@DisplayName("同じ列で先頭から末尾へ動かしても、連番のまま")
	void moveWithinColumn() throws Exception {
		long a = create("A", "todo");
		create("B", "todo");
		create("C", "todo");

		assertThat(send(mvc.patch().uri("/api/cards/" + a + "/move"), "{\"status\":\"todo\",\"position\":2}")).hasStatusOk();

		assertThat(column("todo")).containsExactly("B:0", "C:1", "A:2");
	}

	@Test
	@DisplayName("存在しないカード：編集・移動・削除は 404")
	void notFound() throws Exception {
		assertThat(send(mvc.put().uri("/api/cards/999999"), "{\"title\":\"x\",\"priority\":\"low\"}")).hasStatus(404);
		assertThat(send(mvc.patch().uri("/api/cards/999999/move"), "{\"status\":\"todo\",\"position\":0}")).hasStatus(404);
		assertThat(mvc.delete().uri("/api/cards/999999").exchange()).hasStatus(404);
	}

	@Test
	@DisplayName("列の名前が不正な並び替えは 400")
	void invalidColumnSort() throws Exception {
		assertThat(send(mvc.post().uri("/api/columns/xxx/sort"), "{\"by\":\"title\"}")).hasStatus(400);
	}

	@Test
	@DisplayName("NUL 文字：500 ではなく 400（DB まで届かない）")
	void nulIs400() throws Exception {
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"a\\u0000b\"}")).hasStatus(400);
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"x\",\"description\":\"a\\u0000b\"}")).hasStatus(400);
	}

	@Test
	@DisplayName("極端な日付：500 ではなく 400")
	void extremeDateIs400() throws Exception {
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"x\",\"dueDate\":\"+999999999-01-01\"}")).hasStatus(400);
	}

	@Test
	@DisplayName("範囲の端の日付（2000-01-01 / 2100-12-31）は、DB に保存できて、そのまま読める")
	void boundaryDatesStored() throws Exception {
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"x\",\"dueDate\":\"2000-01-01\"}")).hasStatus(201);
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"y\",\"dueDate\":\"2100-12-31\"}")).hasStatus(201);

		JsonNode cards = body(mvc.get().uri("/api/cards").exchange()).get("cards");
		assertThat(cards.get(0).get("dueDate").asText()).isEqualTo("2000-01-01");
		assertThat(cards.get(1).get("dueDate").asText()).isEqualTo("2100-12-31");
	}

	@Test
	@DisplayName("本文が 16 KB を超えると 413")
	void tooLarge() throws Exception {
		assertThat(send(mvc.post().uri("/api/cards"), "{\"title\":\"x\",\"description\":\"" + "a".repeat(20000) + "\"}"))
				.hasStatus(413);
	}

	@Test
	@DisplayName("許可していない Host は 403")
	void hostRejected() throws Exception {
		assertThat(mvc.get().uri("/api/cards").header("Host", "evil.example").exchange()).hasStatus(403);
	}
}
