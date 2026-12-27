package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 仕事係（CardService）の、計算の手順のテスト。
 * 倉庫係（CardRepository）は偽物に置き換えるので、DB も Docker も使わない。
 */
@ExtendWith(MockitoExtension.class)
class CardServiceTest {

	@Mock
	CardRepository cardRepository;

	@InjectMocks
	CardService cardService;

	// 位置だけを見たいときの、短い書き方
	private static List<String> titles(List<CardResponse> cards) {
		return cards.stream().map(CardResponse::title).toList();
	}

	private static List<Long> ids(List<Card> cards) {
		return cards.stream().map(Card::getId).toList();
	}

	@Nested
	@DisplayName("一覧（findAll）")
	class FindAll {

		@Test
		@DisplayName("列の順（未着手→作業中→完了）、同じ列なら position の順、それも同じなら id の順に並べる")
		void sortedByColumnThenPositionThenId() {
			when(cardRepository.findAll()).thenReturn(List.of(
					CardFixtures.card(1, "完了1", "done", 0),
					CardFixtures.card(2, "作業中の2番目", "doing", 1),
					CardFixtures.card(3, "未着手", "todo", 0),
					CardFixtures.card(4, "作業中の1番目", "doing", 0),
					CardFixtures.card(6, "同じ位置のid大", "doing", 2),
					CardFixtures.card(5, "同じ位置のid小", "doing", 2)));

			assertThat(titles(cardService.findAll()))
					.containsExactly("未着手", "作業中の1番目", "作業中の2番目", "同じ位置のid小", "同じ位置のid大", "完了1");
		}
	}

	@Nested
	@DisplayName("登録（create）")
	class Create {

		// 保存した Card を、そのまま返す（id と createdAt は DB の代わりにここで入れる）
		private void stubSave() {
			when(cardRepository.saveAndFlush(any(Card.class))).thenAnswer(invocation -> {
				Card saved = invocation.getArgument(0);
				ReflectionTestUtils.setField(saved, "id", 100L);
				ReflectionTestUtils.setField(saved, "createdAt", Instant.parse("2026-12-20T00:00:00Z"));
				return saved;
			});
		}

		@Test
		@DisplayName("priority と status を省略すると、medium と todo になり、その列の末尾に入る")
		void defaultsAndAppendsToEnd() {
			stubSave();
			when(cardRepository.nextPosition("todo")).thenReturn(4);

			CardResponse response = cardService.create(new CreateCardRequest("牛乳を買う", null, null, null, null));

			assertThat(response.priority()).isEqualTo("medium");
			assertThat(response.status()).isEqualTo("todo");
			assertThat(response.position()).isEqualTo(4);
		}

		@Test
		@DisplayName("指定した値は、そのまま使う（列の末尾の位置は、指定した列で調べる）")
		void usesGivenValues() {
			stubSave();
			when(cardRepository.nextPosition("doing")).thenReturn(0);

			CardResponse response = cardService.create(new CreateCardRequest(
					"レポート", "3ページ", "high", LocalDate.of(2026, 12, 25), "doing"));

			ArgumentCaptor<Card> saved = ArgumentCaptor.forClass(Card.class);
			verify(cardRepository).saveAndFlush(saved.capture());
			assertThat(saved.getValue().getTitle()).isEqualTo("レポート");
			assertThat(saved.getValue().getDescription()).isEqualTo("3ページ");
			assertThat(response.priority()).isEqualTo("high");
			assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 12, 25));
			assertThat(response.status()).isEqualTo("doing");
			assertThat(response.position()).isZero();
		}
	}

	@Nested
	@DisplayName("編集（update）")
	class Update {

		@Test
		@DisplayName("4項目だけが変わり、列・位置・作成日時は変わらない")
		void changesOnlyFourFields() {
			Card card = CardFixtures.card(7, "古いタイトル", "low", null, "doing", 2, Instant.parse("2026-12-01T00:00:00Z"));
			when(cardRepository.findById(7L)).thenReturn(Optional.of(card));

			CardResponse response = cardService.update(7L,
					new UpdateCardRequest("新しいタイトル", "説明", "high", LocalDate.of(2026, 12, 31)));

			assertThat(response.title()).isEqualTo("新しいタイトル");
			assertThat(response.description()).isEqualTo("説明");
			assertThat(response.priority()).isEqualTo("high");
			assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
			assertThat(response.status()).isEqualTo("doing");
			assertThat(response.position()).isEqualTo(2);
			assertThat(response.createdAt().toInstant()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
		}

		@Test
		@DisplayName("説明と期限を null にすると、空になる")
		void canClearDescriptionAndDueDate() {
			Card card = CardFixtures.card(7, "x", "low", LocalDate.of(2026, 12, 1), "todo", 0, Instant.parse("2026-12-01T00:00:00Z"));
			ReflectionTestUtils.setField(card, "description", "消したい説明");
			when(cardRepository.findById(7L)).thenReturn(Optional.of(card));

			CardResponse response = cardService.update(7L, new UpdateCardRequest("x", null, "low", null));

			assertThat(response.description()).isNull();
			assertThat(response.dueDate()).isNull();
		}

		@Test
		@DisplayName("カードがなければ CardNotFoundException")
		void notFound() {
			when(cardRepository.findById(99L)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> cardService.update(99L, new UpdateCardRequest("x", null, "low", null)))
					.isInstanceOf(CardNotFoundException.class);
		}
	}

	@Nested
	@DisplayName("削除（delete）")
	class Delete {

		@Test
		@DisplayName("カードを消して、同じ列の後ろを詰める更新を呼ぶ")
		void deletesAndClosesGap() {
			Card card = CardFixtures.card(3, "消す", "doing", 1);
			when(cardRepository.findById(3L)).thenReturn(Optional.of(card));

			cardService.delete(3L);

			verify(cardRepository).delete(card);
			verify(cardRepository).closeGap("doing", 1);
		}

		@Test
		@DisplayName("カードがなければ CardNotFoundException（何も消さず、詰めもしない）")
		void notFound() {
			when(cardRepository.findById(99L)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> cardService.delete(99L)).isInstanceOf(CardNotFoundException.class);
			verify(cardRepository, never()).delete(any(Card.class));
			verify(cardRepository, never()).closeGap(anyString(), org.mockito.ArgumentMatchers.anyInt());
		}
	}

	@Nested
	@DisplayName("移動（move）")
	class Move {

		// todo: A(0) B(1) C(2)、doing: X(0) Y(1) を用意する
		private final Card a = CardFixtures.card(1, "A", "todo", 0);
		private final Card b = CardFixtures.card(2, "B", "todo", 1);
		private final Card c = CardFixtures.card(3, "C", "todo", 2);
		private final Card x = CardFixtures.card(4, "X", "doing", 0);
		private final Card y = CardFixtures.card(5, "Y", "doing", 1);

		private void stubTodoOnly() {
			when(cardRepository.findById(b.getId())).thenReturn(Optional.of(b));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("todo")).thenReturn(List.of(a, b, c));
		}

		private void stubTodoAndDoing(Card moving) {
			when(cardRepository.findById(moving.getId())).thenReturn(Optional.of(moving));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("todo")).thenReturn(List.of(a, b, c));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("doing")).thenReturn(List.of(x, y));
		}

		@Test
		@DisplayName("同じ列で、後ろへ動かす（B を末尾へ → A, C, B）")
		void sameColumnToBack() {
			stubTodoOnly();

			CardResponse response = cardService.move(2L, new MoveCardRequest("todo", 2));

			assertThat(response.position()).isEqualTo(2);
			assertThat(a.getPosition()).isZero();
			assertThat(c.getPosition()).isEqualTo(1);
			assertThat(b.getPosition()).isEqualTo(2);
		}

		@Test
		@DisplayName("同じ列で、先頭へ動かす（B を先頭へ → B, A, C）")
		void sameColumnToFront() {
			stubTodoOnly();

			cardService.move(2L, new MoveCardRequest("todo", 0));

			assertThat(b.getPosition()).isZero();
			assertThat(a.getPosition()).isEqualTo(1);
			assertThat(c.getPosition()).isEqualTo(2);
		}

		@Test
		@DisplayName("位置が列の枚数より大きければ、末尾に丸める")
		void clampsToEnd() {
			stubTodoOnly();

			CardResponse response = cardService.move(2L, new MoveCardRequest("todo", 999));

			assertThat(response.position()).isEqualTo(2);
			assertThat(c.getPosition()).isEqualTo(1);
		}

		@Test
		@DisplayName("別の列の途中へ動かすと、移動先は差し込み、移動元は詰める")
		void toAnotherColumnMiddle() {
			stubTodoAndDoing(b);

			CardResponse response = cardService.move(2L, new MoveCardRequest("doing", 1));

			assertThat(response.status()).isEqualTo("doing");
			assertThat(response.position()).isEqualTo(1);
			// 移動先：X(0) B(1) Y(2)
			assertThat(x.getPosition()).isZero();
			assertThat(b.getStatus()).isEqualTo("doing");
			assertThat(b.getPosition()).isEqualTo(1);
			assertThat(y.getPosition()).isEqualTo(2);
			// 移動元：A(0) C(1)
			assertThat(a.getPosition()).isZero();
			assertThat(c.getPosition()).isEqualTo(1);
			assertThat(a.getStatus()).isEqualTo("todo");
			assertThat(c.getStatus()).isEqualTo("todo");
		}

		@Test
		@DisplayName("空の列へ動かすと、位置 0 になり、移動元は詰める")
		void toEmptyColumn() {
			when(cardRepository.findById(b.getId())).thenReturn(Optional.of(b));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("todo")).thenReturn(List.of(a, b, c));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("done")).thenReturn(List.of());

			CardResponse response = cardService.move(2L, new MoveCardRequest("done", 5));

			assertThat(response.status()).isEqualTo("done");
			assertThat(response.position()).isZero();
			assertThat(a.getPosition()).isZero();
			assertThat(c.getPosition()).isEqualTo(1);
		}

		@Test
		@DisplayName("カードがなければ CardNotFoundException")
		void notFound() {
			when(cardRepository.findById(99L)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> cardService.move(99L, new MoveCardRequest("todo", 0)))
					.isInstanceOf(CardNotFoundException.class);
		}
	}

	@Nested
	@DisplayName("並び替え（sort）")
	class Sort {

		private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
		private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");
		private static final Instant T3 = Instant.parse("2026-12-03T00:00:00Z");

		private List<CardResponse> sort(List<Card> inColumn, String by) {
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("doing")).thenReturn(inColumn);
			return cardService.sort("doing", by);
		}

		@Test
		@DisplayName("優先度順：高 → 中 → 低。同じ優先度は、今の並びのまま")
		void byPriority() {
			List<CardResponse> result = sort(List.of(
					CardFixtures.card(1, "低1", "low", null, "doing", 0, T1),
					CardFixtures.card(2, "高1", "high", null, "doing", 1, T1),
					CardFixtures.card(3, "中1", "medium", null, "doing", 2, T1),
					CardFixtures.card(4, "高2", "high", null, "doing", 3, T1),
					CardFixtures.card(5, "低2", "low", null, "doing", 4, T1)), "priority");

			assertThat(titles(result)).containsExactly("高1", "高2", "中1", "低1", "低2");
			assertThat(result.stream().map(CardResponse::position)).containsExactly(0, 1, 2, 3, 4);
		}

		@Test
		@DisplayName("期限順：近い順。期限なしは最後")
		void byDueDate() {
			List<CardResponse> result = sort(List.of(
					CardFixtures.card(1, "なし", "medium", null, "doing", 0, T1),
					CardFixtures.card(2, "遠い", "medium", LocalDate.of(2027, 1, 31), "doing", 1, T1),
					CardFixtures.card(3, "近い", "medium", LocalDate.of(2026, 12, 25), "doing", 2, T1),
					CardFixtures.card(4, "なし2", "medium", null, "doing", 3, T1)), "dueDate");

			assertThat(titles(result)).containsExactly("近い", "遠い", "なし", "なし2");
		}

		@Test
		@DisplayName("タイトル順：英字 → ひらがな・カタカナ（読み順） → 漢字")
		void byTitle() {
			List<CardResponse> result = sort(List.of(
					CardFixtures.card(1, "漢字", "doing", 0),
					CardFixtures.card(2, "かな", "doing", 1),
					CardFixtures.card(3, "banana", "doing", 2),
					CardFixtures.card(4, "アイス", "doing", 3),
					CardFixtures.card(5, "apple", "doing", 4),
					CardFixtures.card(6, "いちご", "doing", 5)), "title");

			assertThat(titles(result)).containsExactly("apple", "banana", "アイス", "いちご", "かな", "漢字");
		}

		@Test
		@DisplayName("追加順：作成日時が古い順")
		void byCreatedAt() {
			List<CardResponse> result = sort(List.of(
					CardFixtures.card(1, "新しい", "medium", null, "doing", 0, T3),
					CardFixtures.card(2, "古い", "medium", null, "doing", 1, T1),
					CardFixtures.card(3, "真ん中", "medium", null, "doing", 2, T2)), "createdAt");

			assertThat(titles(result)).containsExactly("古い", "真ん中", "新しい");
		}

		@Test
		@DisplayName("並べ替えたあと、カードの position が 0, 1, 2, … に振り直される")
		void renumbers() {
			Card low = CardFixtures.card(1, "低", "low", null, "doing", 5, T1);
			Card high = CardFixtures.card(2, "高", "high", null, "doing", 9, T1);

			sort(List.of(low, high), "priority");

			assertThat(high.getPosition()).isZero();
			assertThat(low.getPosition()).isEqualTo(1);
			assertThat(ids(List.of(high, low))).containsExactly(2L, 1L);
		}

		@Test
		@DisplayName("カードが 0 枚でも、エラーにならない")
		void emptyColumn() {
			assertThat(sort(List.of(), "title")).isEmpty();
		}

		@Test
		@DisplayName("列の名前が todo / doing / done 以外なら InvalidColumnException（DB は見に行かない）")
		void invalidColumn() {
			assertThatThrownBy(() -> cardService.sort("xxx", "title")).isInstanceOf(InvalidColumnException.class);
			verifyNoInteractions(cardRepository);
		}
	}

	@Nested
	@DisplayName("同時操作への備え（並びを変える処理は、最初に順番待ちの札を取る）")
	class Locking {

		private InOrder lockThenRead() {
			return inOrder(cardRepository);
		}

		@Test
		@DisplayName("登録：札 → 末尾の位置を調べる")
		void create() {
			when(cardRepository.saveAndFlush(any(Card.class))).thenAnswer(invocation -> {
				Card saved = invocation.getArgument(0);
				ReflectionTestUtils.setField(saved, "createdAt", Instant.parse("2026-12-20T00:00:00Z"));
				return saved;
			});

			cardService.create(new CreateCardRequest("x", null, null, null, null));

			InOrder order = lockThenRead();
			order.verify(cardRepository).lockBoard();
			order.verify(cardRepository).nextPosition("todo");
		}

		@Test
		@DisplayName("編集：札 → カードを読む")
		void update() {
			when(cardRepository.findById(7L)).thenReturn(Optional.of(CardFixtures.card(7, "x", "todo", 0)));

			cardService.update(7L, new UpdateCardRequest("y", null, "low", null));

			InOrder order = lockThenRead();
			order.verify(cardRepository).lockBoard();
			order.verify(cardRepository).findById(7L);
		}

		@Test
		@DisplayName("削除：札 → カードを読む")
		void delete() {
			when(cardRepository.findById(7L)).thenReturn(Optional.of(CardFixtures.card(7, "x", "todo", 0)));

			cardService.delete(7L);

			InOrder order = lockThenRead();
			order.verify(cardRepository).lockBoard();
			order.verify(cardRepository).findById(7L);
		}

		@Test
		@DisplayName("移動：札 → カードを読む")
		void move() {
			Card card = CardFixtures.card(7, "x", "todo", 0);
			when(cardRepository.findById(7L)).thenReturn(Optional.of(card));
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("todo")).thenReturn(List.of(card));

			cardService.move(7L, new MoveCardRequest("todo", 0));

			InOrder order = lockThenRead();
			order.verify(cardRepository).lockBoard();
			order.verify(cardRepository).findById(7L);
		}

		@Test
		@DisplayName("並び替え：札 → 列のカードを読む")
		void sort() {
			when(cardRepository.findByStatusOrderByPositionAscIdAsc("todo")).thenReturn(List.of());

			cardService.sort("todo", "title");

			InOrder order = lockThenRead();
			order.verify(cardRepository).lockBoard();
			order.verify(cardRepository).findByStatusOrderByPositionAscIdAsc("todo");
		}

		@Test
		@DisplayName("一覧（読むだけ）は、札を取らない（待たされない）")
		void findAllDoesNotLock() {
			when(cardRepository.findAll()).thenReturn(List.of());

			cardService.findAll();

			verify(cardRepository, never()).lockBoard();
		}
	}
}
