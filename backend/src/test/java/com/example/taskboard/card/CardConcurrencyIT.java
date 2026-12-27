package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.taskboard.PostgresTestContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 同時操作のテスト（本物の PostgreSQL）。
 * 複数のスレッドが、同じ瞬間に API を叩く。「同時に操作しても、順番（position）が壊れず、500 にもならない」ことを確かめる。
 * テスト専用のコンテナを使うので、あなたの本物の DB には触れない。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
class CardConcurrencyIT {

	private static final List<String> COLUMNS = List.of("todo", "doing", "done");

	@Autowired
	MockMvcTester mvc;

	@Autowired
	CardRepository repository;

	private final JsonMapper json = JsonMapper.builder().build();

	@BeforeEach
	void cleanTable() {
		repository.deleteAllInBatch();
	}

	// 同時に実行するリクエストを、全員そろってから一斉にスタートさせ、HTTP ステータスの一覧を返す
	private List<Integer> runAtOnce(List<Callable<Integer>> requests) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(requests.size());
		try {
			CountDownLatch ready = new CountDownLatch(requests.size());
			CountDownLatch go = new CountDownLatch(1);
			List<Future<Integer>> futures = new ArrayList<>();
			for (Callable<Integer> request : requests) {
				futures.add(pool.submit(() -> {
					ready.countDown();
					go.await();
					return request.call();
				}));
			}
			ready.await();
			go.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> future : futures) {
				statuses.add(future.get());
			}
			return statuses;
		} finally {
			pool.shutdownNow();
		}
	}

	private int send(org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder builder, String body) {
		return builder.contentType(MediaType.APPLICATION_JSON).content(body).exchange().getResponse().getStatus();
	}

	private long createOne(String title, String status) throws Exception {
		var result = mvc.post().uri("/api/cards").contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"" + title + "\",\"status\":\"" + status + "\"}").exchange();
		return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("id").asLong();
	}

	// 列ごとの position の一覧（並び順どおり）
	private Map<String, List<Integer>> positionsByColumn() throws Exception {
		JsonNode cards = json.readTree(
				mvc.get().uri("/api/cards").exchange().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("cards");
		Map<String, List<Integer>> result = new TreeMap<>();
		COLUMNS.forEach(c -> result.put(c, new ArrayList<>()));
		for (JsonNode card : cards) {
			result.get(card.get("status").asText()).add(card.get("position").asInt());
		}
		return result;
	}

	private void assertContiguous(Map<String, List<Integer>> positions) {
		positions.forEach((column, list) -> {
			List<Integer> expected = new ArrayList<>();
			for (int i = 0; i < list.size(); i++) {
				expected.add(i);
			}
			assertThat(list).as("列 %s の position は 0,1,2… の連番", column).isEqualTo(expected);
		});
	}

	@Test
	@DisplayName("20 件を同時に登録しても、全員 201 で、position は 0〜19 の連番（重複なし）")
	void concurrentCreates() throws Exception {
		List<Callable<Integer>> requests = new ArrayList<>();
		for (int i = 0; i < 20; i++) {
			String title = "card" + i;
			requests.add(() -> send(mvc.post().uri("/api/cards"), "{\"title\":\"" + title + "\",\"status\":\"doing\"}"));
		}

		List<Integer> statuses = runAtOnce(requests);

		assertThat(statuses).containsOnly(201);
		Map<String, List<Integer>> positions = positionsByColumn();
		assertThat(positions.get("doing")).hasSize(20);
		assertContiguous(positions);
	}

	@Test
	@DisplayName("同じカードを同時に削除すると、1 件だけ 204、残りは 404（500 にならない）")
	void concurrentDeleteSameCard() throws Exception {
		long id = createOne("消す", "todo");
		createOne("残る", "todo");

		List<Callable<Integer>> requests = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			requests.add(() -> mvc.delete().uri("/api/cards/" + id).exchange().getResponse().getStatus());
		}

		List<Integer> statuses = runAtOnce(requests);

		assertThat(statuses.stream().filter(s -> s == 204)).hasSize(1);
		assertThat(statuses.stream().filter(s -> s == 404)).hasSize(7);
		assertContiguous(positionsByColumn());
	}

	@RepeatedTest(5)
	@DisplayName("移動・並び替え・編集・削除・登録を入り混ぜて同時に実行しても、500 にならず、各列の position は連番")
	void mixedOperations() throws Exception {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			ids.add(createOne("seed" + i, COLUMNS.get(i % 3)));
		}
		Random random = new Random(42);
		List<Callable<Integer>> requests = new ArrayList<>();
		int deletes = 0;
		int creates = 0;
		for (int i = 0; i < 48; i++) {
			int n = i;
			switch (i % 6) {
				case 0, 1 -> { // 移動（別の列・同じ列・大きすぎる位置を混ぜる）
					long id = ids.get(random.nextInt(ids.size()));
					String column = COLUMNS.get(random.nextInt(3));
					int position = random.nextInt(8);
					requests.add(() -> send(mvc.patch().uri("/api/cards/" + id + "/move"),
							"{\"status\":\"" + column + "\",\"position\":" + position + "}"));
				}
				case 2 -> { // 並び替え
					String column = COLUMNS.get(random.nextInt(3));
					String by = List.of("priority", "dueDate", "title", "createdAt").get(random.nextInt(4));
					requests.add(() -> send(mvc.post().uri("/api/columns/" + column + "/sort"), "{\"by\":\"" + by + "\"}"));
				}
				case 3 -> { // 編集
					long id = ids.get(random.nextInt(ids.size()));
					requests.add(() -> send(mvc.put().uri("/api/cards/" + id),
							"{\"title\":\"edit" + n + "\",\"priority\":\"high\"}"));
				}
				case 4 -> { // 登録
					creates++;
					String column = COLUMNS.get(random.nextInt(3));
					requests.add(() -> send(mvc.post().uri("/api/cards"),
							"{\"title\":\"new" + n + "\",\"status\":\"" + column + "\"}"));
				}
				default -> { // 削除（同じカードを 2 回消さないよう、削除は 4 枚まで）
					if (deletes < 4) {
						long id = ids.get(deletes);
						deletes++;
						requests.add(() -> mvc.delete().uri("/api/cards/" + id).exchange().getResponse().getStatus());
					}
				}
			}
		}

		List<Integer> statuses = runAtOnce(requests);

		// 削除したカードを、移動・編集の相手に選んでいると 404 になり得る。500 系だけは、絶対に出てはいけない
		assertThat(statuses).as("HTTP ステータス").allMatch(s -> s < 500);
		Map<String, List<Integer>> positions = positionsByColumn();
		assertThat(positions.values().stream().mapToInt(List::size).sum()).isEqualTo(12 - deletes + creates);
		assertContiguous(positions);
	}
}
