package com.example.taskboard.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Host ヘッダー検査（HostHeaderFilter）のテスト。Spring を起動せず、フィルターだけを直接動かす。
 * 「許可した名前なら次へ通す／それ以外は 403」を確かめる。
 */
class HostHeaderFilterTest {

	// application.yml と同じ許可リスト
	private final HostHeaderFilter filter = new HostHeaderFilter(List.of("localhost", "127.0.0.1", "[::1]"));

	private record Result(MockHttpServletResponse response, MockFilterChain chain) {
		boolean passed() {
			return chain.getRequest() != null;
		}
	}

	private Result call(String method, String host) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/cards");
		if (host != null) {
			request.addHeader("Host", host);
		}
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();
		filter.doFilter(request, response, chain);
		return new Result(response, chain);
	}

	@ParameterizedTest(name = "Host = {0}")
	@ValueSource(strings = { "localhost", "localhost:8080", "localhost:5173", "127.0.0.1", "127.0.0.1:8080",
			"[::1]", "[::1]:8080", "LOCALHOST", "LocalHost:5173" })
	@DisplayName("許可した Host（ポート違い・大文字小文字違いを含む）は通る")
	void allowed(String host) throws Exception {
		Result result = call("GET", host);

		assertThat(result.passed()).isTrue();
		assertThat(result.response().getStatus()).isEqualTo(200);
	}

	@ParameterizedTest(name = "Host = {0}")
	@ValueSource(strings = { "evil.example", "evil.example:8080", "localhost.evil.example", "evil-localhost",
			"127.0.0.2", "127.0.0.1.evil.example", "0.0.0.0", "[::2]", "192.168.0.10:8080", "example.com" })
	@DisplayName("許可していない Host は 403。JSON で理由を返し、次へは通さない")
	void rejected(String host) throws Exception {
		Result result = call("GET", host);

		assertThat(result.passed()).isFalse();
		assertThat(result.response().getStatus()).isEqualTo(403);
		assertThat(result.response().getContentType()).startsWith("application/json");
		assertThat(result.response().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
				.isEqualTo("{\"message\":\"許可されていない Host です\",\"errors\":[]}");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD" })
	@DisplayName("どのメソッドでも効く（許可外の Host は 403）")
	void allMethods(String method) throws Exception {
		assertThat(call(method, "evil.example").response().getStatus()).isEqualTo(403);
		assertThat(call(method, "localhost").passed()).isTrue();
	}

	@Test
	@DisplayName("許可リストの前後の空白や大文字は無視して、正しく読み込む")
	void configIsNormalized() throws Exception {
		HostHeaderFilter custom = new HostHeaderFilter(List.of(" Example.COM ", "localhost"));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cards");
		request.addHeader("Host", "example.com");
		MockFilterChain chain = new MockFilterChain();

		custom.doFilter(request, new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isNotNull();
	}
}
