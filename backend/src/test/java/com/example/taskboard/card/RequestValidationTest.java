package com.example.taskboard.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * 受け取る JSON の「入力のルール」（Bean Validation）だけを、直接確かめるテスト。
 * Spring も Web も使わないので、とても速い。
 */
class RequestValidationTest {

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	// 違反のあった項目名の一覧（違反がなければ空）
	private static <T> Set<String> badFields(T request) {
		return validator.validate(request).stream()
				.map(ConstraintViolation::getPropertyPath)
				.map(Object::toString)
				.collect(Collectors.toSet());
	}

	private static CreateCardRequest create(String title, String description, String priority, LocalDate dueDate, String status) {
		return new CreateCardRequest(title, description, priority, dueDate, status);
	}

	private static UpdateCardRequest update(String title, String description, String priority, LocalDate dueDate) {
		return new UpdateCardRequest(title, description, priority, dueDate);
	}

	@Test
	@DisplayName("正しい登録は、違反なし（省略できる項目は null でよい）")
	void validCreate() {
		assertThat(badFields(create("牛乳を買う", null, null, null, null))).isEmpty();
		assertThat(badFields(create("牛乳", "低脂肪", "high", LocalDate.of(2026, 12, 25), "doing"))).isEmpty();
	}

	@Test
	@DisplayName("title：空・空白だけ・null は不可、50 文字まで")
	void title() {
		assertThat(badFields(create("", null, null, null, null))).containsExactly("title");
		assertThat(badFields(create("   ", null, null, null, null))).containsExactly("title");
		assertThat(badFields(create(null, null, null, null, null))).containsExactly("title");
		assertThat(badFields(create("あ".repeat(50), null, null, null, null))).isEmpty();
		assertThat(badFields(create("あ".repeat(51), null, null, null, null))).containsExactly("title");
	}

	@Test
	@DisplayName("description：500 文字まで（null は可）")
	void description() {
		assertThat(badFields(create("x", "あ".repeat(500), null, null, null))).isEmpty();
		assertThat(badFields(create("x", "あ".repeat(501), null, null, null))).containsExactly("description");
	}

	@ParameterizedTest(name = "title = 「{0}」")
	@ValueSource(strings = { "a\u0000b", "\u0000", "末尾\u0000" })
	@DisplayName("NUL 文字を含む title は不可（登録・編集とも）")
	void nulInTitle(String title) {
		assertThat(badFields(create(title, null, null, null, null))).containsExactly("title");
		assertThat(badFields(update(title, null, "low", null))).containsExactly("title");
	}

	@Test
	@DisplayName("NUL 文字を含む description は不可。改行・タブ・絵文字は可")
	void nulInDescription() {
		assertThat(badFields(create("x", "a\u0000b", null, null, null))).containsExactly("description");
		assertThat(badFields(update("x", "a\u0000b", "low", null))).containsExactly("description");
		assertThat(badFields(create("x", "1行目\n2行目\tタブ😀", null, null, null))).isEmpty();
		assertThat(badFields(create("改行\r\n😀", null, null, null, null))).isEmpty();
	}

	@Test
	@DisplayName("priority：high / medium / low だけ（登録は省略可、編集は必須）")
	void priority() {
		for (String ok : new String[] { "high", "medium", "low" }) {
			assertThat(badFields(create("x", null, ok, null, null))).isEmpty();
			assertThat(badFields(update("x", null, ok, null))).isEmpty();
		}
		assertThat(badFields(create("x", null, "urgent", null, null))).containsExactly("priority");
		assertThat(badFields(create("x", null, "HIGH", null, null))).containsExactly("priority");
		assertThat(badFields(update("x", null, null, null))).containsExactly("priority");
		assertThat(badFields(update("x", null, "urgent", null))).containsExactly("priority");
	}

	@Test
	@DisplayName("status：todo / doing / done だけ（登録は省略可）")
	void status() {
		for (String ok : new String[] { "todo", "doing", "done" }) {
			assertThat(badFields(create("x", null, null, null, ok))).isEmpty();
		}
		assertThat(badFields(create("x", null, null, null, "xxx"))).containsExactly("status");
	}

	@Test
	@DisplayName("dueDate：2000-01-01〜2100-12-31 は可（境界を含む）、範囲外は不可、null は可")
	void dueDate() {
		assertThat(badFields(create("x", null, null, LocalDate.of(2000, 1, 1), null))).isEmpty();
		assertThat(badFields(create("x", null, null, LocalDate.of(2100, 12, 31), null))).isEmpty();
		assertThat(badFields(create("x", null, null, null, null))).isEmpty();
		assertThat(badFields(create("x", null, null, LocalDate.of(1999, 12, 31), null))).containsExactly("dueDate");
		assertThat(badFields(create("x", null, null, LocalDate.of(2101, 1, 1), null))).containsExactly("dueDate");
		assertThat(badFields(create("x", null, null, LocalDate.MAX, null))).containsExactly("dueDate");
		assertThat(badFields(create("x", null, null, LocalDate.MIN, null))).containsExactly("dueDate");
		assertThat(badFields(update("x", null, "low", LocalDate.of(2101, 1, 1)))).containsExactly("dueDate");
	}

	@Test
	@DisplayName("複数の項目が同時に違反なら、全部の項目名が出る")
	void multipleViolations() {
		assertThat(badFields(create("", "あ".repeat(501), "urgent", LocalDate.of(2101, 1, 1), "xxx")))
				.containsExactlyInAnyOrder("title", "description", "priority", "dueDate", "status");
	}

	@Test
	@DisplayName("移動：status は必須で決まった値、position は 0 以上で必須")
	void move() {
		assertThat(badFields(new MoveCardRequest("doing", 0))).isEmpty();
		assertThat(badFields(new MoveCardRequest("doing", 999))).isEmpty();
		assertThat(badFields(new MoveCardRequest(null, 0))).containsExactly("status");
		assertThat(badFields(new MoveCardRequest("xxx", 0))).containsExactly("status");
		assertThat(badFields(new MoveCardRequest("doing", null))).containsExactly("position");
		assertThat(badFields(new MoveCardRequest("doing", -1))).containsExactly("position");
	}

	@Test
	@DisplayName("並び替え：by は必須で、4 つの基準のどれか")
	void sort() {
		for (String ok : new String[] { "priority", "dueDate", "title", "createdAt" }) {
			assertThat(badFields(new SortCardsRequest(ok))).isEmpty();
		}
		assertThat(badFields(new SortCardsRequest(null))).containsExactly("by");
		assertThat(badFields(new SortCardsRequest("x"))).containsExactly("by");
	}
}
