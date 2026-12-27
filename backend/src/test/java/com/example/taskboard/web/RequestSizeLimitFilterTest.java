package com.example.taskboard.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 本文サイズの上限（RequestSizeLimitFilter、16384 バイト）のテスト。
 * Spring を起動せず、フィルターだけを直接動かす。
 */
class RequestSizeLimitFilterTest {

	private static final int LIMIT = 16 * 1024;

	private final RequestSizeLimitFilter filter = new RequestSizeLimitFilter();

	/** 次の係に渡されたリクエストを、覚えておくだけのダミー。 */
	private static class Capture implements FilterChain {
		HttpServletRequest passed;

		@Override
		public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response) {
			passed = (HttpServletRequest) request;
		}
	}

	// 本文が bytes バイトのリクエスト。申告する Content-Length（-1 なら「知らせない」＝分割送信）を指定できる
	private static MockHttpServletRequest request(int bytes, long declaredLength) {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/cards") {
			@Override
			public long getContentLengthLong() {
				return declaredLength;
			}
		};
		request.setContent(new byte[bytes]);
		request.setContentType("application/json");
		return request;
	}

	@Test
	@DisplayName("ちょうど 16384 バイトは通る")
	void exactlyLimit() throws Exception {
		Capture chain = new Capture();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request(LIMIT, LIMIT), response, chain);

		assertThat(chain.passed).isNotNull();
		assertThat(response.getStatus()).isEqualTo(200);
	}

	@Test
	@DisplayName("16385 バイトは 413。JSON で理由を返し、次へは通さない")
	void overLimit() throws Exception {
		Capture chain = new Capture();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request(LIMIT + 1, LIMIT + 1), response, chain);

		assertThat(chain.passed).isNull();
		assertThat(response.getStatus()).isEqualTo(413);
		assertThat(response.getContentType()).startsWith("application/json");
		assertThat(response.getContentAsString(StandardCharsets.UTF_8))
				.isEqualTo("{\"message\":\"送られた内容が大きすぎます\",\"errors\":[]}");
		assertThat(response.getHeader("Connection")).isEqualTo("close");
	}

	@Test
	@DisplayName("巨大（50 MB と申告）でも、本文は読まずに 413")
	void hugeIsRejectedWithoutReading() throws Exception {
		MockHttpServletRequest request = request(0, 50L * 1024 * 1024);
		Capture chain = new Capture();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(chain.passed).isNull();
		assertThat(response.getStatus()).isEqualTo(413);
	}

	@Test
	@DisplayName("本文なし（GET など）は通る")
	void noBody() throws Exception {
		Capture chain = new Capture();

		filter.doFilter(new MockHttpServletRequest("GET", "/api/cards"), new MockHttpServletResponse(), chain);

		assertThat(chain.passed).isNotNull();
	}

	@Test
	@DisplayName("Content-Length がなくても、上限ちょうどまでは読める")
	void chunkedUnderLimit() throws Exception {
		Capture chain = new Capture();

		filter.doFilter(request(LIMIT, -1), new MockHttpServletResponse(), chain);

		assertThat(chain.passed.getInputStream().readAllBytes()).hasSize(LIMIT);
	}

	@Test
	@DisplayName("Content-Length がなく、上限を超えたら、読み込みの途中で打ち切る（IOException）")
	void chunkedOverLimit() throws Exception {
		Capture chain = new Capture();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request(LIMIT + 1, -1), response, chain);

		assertThat(chain.passed).isNotNull(); // 413 にはならず、読む段階で止まる
		assertThatThrownBy(() -> chain.passed.getInputStream().readAllBytes())
				.isInstanceOf(IOException.class)
				.hasMessageContaining("大きすぎます");
	}

	@Test
	@DisplayName("getReader（文字として読む）経由でも、上限を超えたら打ち切る")
	void readerOverLimit() throws Exception {
		Capture chain = new Capture();

		filter.doFilter(request(LIMIT + 1, -1), new MockHttpServletResponse(), chain);

		assertThatThrownBy(() -> chain.passed.getReader().transferTo(java.io.Writer.nullWriter()))
				.isInstanceOf(IOException.class);
	}
}
