package com.example.taskboard.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import jakarta.servlet.RequestDispatcher;

/**
 * /error（コントローラーの外で起きたエラーの受け口）のテスト。
 * Tomcat は、エラーのとき「ステータス」を入れて /error に転送する。それを再現して、返す形を確かめる。
 */
@WebMvcTest(ApiErrorController.class)
class ApiErrorControllerTest {

	@Autowired
	MockMvcTester mvc;

	@ParameterizedTest(name = "ステータス {0}")
	@CsvSource({ "400, リクエストを処理できませんでした", "404, URL が見つかりません", "405, この URL では、そのメソッドは使えません",
			"500, サーバーでエラーが起きました", "503, サーバーでエラーが起きました" })
	@DisplayName("Tomcat が入れたステータスのまま、{ message, errors } で返す")
	void usesGivenStatus(int status, String message) throws Exception {
		var result = mvc.get().uri("/error").requestAttr(RequestDispatcher.ERROR_STATUS_CODE, status).exchange();

		assertThat(result).hasStatus(status);
		assertThat(result).bodyJson().extractingPath("$.message").isEqualTo(message);
		assertThat(result).bodyJson().extractingPath("$.errors").asArray().isEmpty();
		assertThat(result.getResponse().getContentAsString()).doesNotContain("timestamp").doesNotContain("path");
	}

	@Test
	@DisplayName("ステータスが入っていない（直接開いた）・範囲外のときは 404")
	void withoutStatusIs404() {
		assertThat(mvc.get().uri("/error").exchange()).hasStatus(404);
		assertThat(mvc.get().uri("/error").requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 999).exchange()).hasStatus(404);
	}
}
