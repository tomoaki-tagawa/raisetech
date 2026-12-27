package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.example.taskboard.PostgresTestContainer;

import jakarta.persistence.EntityManager;

/**
 * DB（本物の PostgreSQL）を使うテスト：テーブル定義・SQL・制約を確かめる。
 * 各テストは終わるとロールバックされるので、テスト同士は影響しない。
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestContainer.class)
class CardRepositoryIT {

	@Autowired
	CardRepository repository;

	@Autowired
	EntityManager em;

	private Card save(String title, String status, int position) {
		return repository.saveAndFlush(new Card(title, null, "medium", null, status, position));
	}

	// 更新クエリ（closeGap）のあと、DB の最新の値を読み直すため
	private void reload() {
		em.flush();
		em.clear();
	}

	@Test
	@DisplayName("Flyway が作ったテーブルと、Entity が食い違っていない（ddl-auto: validate を通って起動できている）")
	void schemaMatches() {
		assertThat(repository.count()).isZero();
	}

	@Test
	@DisplayName("保存すると id と作成日時を DB が入れる")
	void dbFillsIdAndCreatedAt() {
		Card saved = repository.saveAndFlush(new Card("牛乳", "低脂肪", "high", LocalDate.of(2026, 12, 25), "todo", 0));
		reload();

		Card found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getId()).isPositive();
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getTitle()).isEqualTo("牛乳");
		assertThat(found.getDescription()).isEqualTo("低脂肪");
		assertThat(found.getPriority()).isEqualTo("high");
		assertThat(found.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 25));
	}

	@Test
	@DisplayName("日本語・絵文字・改行も、そのまま保存して読める")
	void unicodeRoundTrip() {
		Card saved = repository.saveAndFlush(new Card("寿司🍣", "1行目\n2行目", "low", null, "todo", 0));
		reload();

		Card found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getTitle()).isEqualTo("寿司🍣");
		assertThat(found.getDescription()).isEqualTo("1行目\n2行目");
	}

	@Test
	@DisplayName("nextPosition：空の列は 0、カードがあれば最大 + 1。ほかの列は数えない")
	void nextPosition() {
		assertThat(repository.nextPosition("todo")).isZero();

		save("a", "todo", 0);
		save("b", "todo", 1);
		save("c", "doing", 0);

		assertThat(repository.nextPosition("todo")).isEqualTo(2);
		assertThat(repository.nextPosition("doing")).isEqualTo(1);
		assertThat(repository.nextPosition("done")).isZero();
	}

	@Test
	@DisplayName("closeGap：指定位置より後ろのカードだけ、同じ列で 1 つ前へ詰める")
	void closeGap() {
		Card a = save("a", "todo", 0);
		Card b = save("b", "todo", 1);
		Card c = save("c", "todo", 2);
		Card d = save("d", "todo", 3);
		Card other = save("other", "doing", 3);

		repository.closeGap("todo", 1); // b（位置 1）が消えた想定
		reload();

		assertThat(positionOf(a)).isZero();
		assertThat(positionOf(b)).isEqualTo(1); // 自分自身（指定位置）は動かさない
		assertThat(positionOf(c)).isEqualTo(1);
		assertThat(positionOf(d)).isEqualTo(2);
		assertThat(positionOf(other)).isEqualTo(3); // ほかの列は動かさない
	}

	private int positionOf(Card card) {
		return repository.findById(card.getId()).orElseThrow().getPosition();
	}

	@Test
	@DisplayName("findByStatusOrderByPositionAscIdAsc：その列だけを、position 順（同じなら id 順）で返す")
	void findByStatusOrdered() {
		Card second = save("second", "todo", 1);
		Card tieLow = save("tie-low-id", "todo", 0);
		Card tieHigh = save("tie-high-id", "todo", 0);
		save("other", "doing", 0);

		List<Card> result = repository.findByStatusOrderByPositionAscIdAsc("todo");

		assertThat(result).extracting(Card::getId).containsExactly(tieLow.getId(), tieHigh.getId(), second.getId());
	}

	@Test
	@DisplayName("DB の CHECK 制約：不正な status は DB が拒否する")
	void invalidStatusRejected() {
		assertThatThrownBy(() -> save("x", "xxx", 0)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("DB の CHECK 制約：不正な priority は DB が拒否する")
	void invalidPriorityRejected() {
		assertThatThrownBy(() -> repository.saveAndFlush(new Card("x", null, "urgent", null, "todo", 0)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("DB の制約：title が 51 文字（VARCHAR(50) 超え）は DB が拒否する")
	void titleTooLongRejected() {
		assertThatThrownBy(() -> save("あ".repeat(51), "todo", 0)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("DB の制約：NUL 文字は PostgreSQL が保存できない（だから入力側で 400 にしている）")
	void nulRejectedByPostgres() {
		assertThatThrownBy(() -> save("a\u0000b", "todo", 0)).isInstanceOf(Exception.class);
	}
}
