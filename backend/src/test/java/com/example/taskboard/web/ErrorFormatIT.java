package com.example.taskboard.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.example.taskboard.PostgresTestContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 本物の HTTP（実際にポートを開いて接続）で、エラーの JSON の形を確かめるテスト。
 * MockMvc は、Tomcat が作るエラー（/error）を通らないため、ここだけは本物のサーバーを使う。
 * どのエラーも { message, errors } の形で、Spring Boot 標準の形（timestamp・path・trace など）を含まないこと。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestContainer.class)
class ErrorFormatIT {

	@Value("${local.server.port}")
	int port;

	private final HttpClient client = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();

	private HttpResponse<String> send(String method, String path, String contentType, String body) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		if (contentType != null) {
			builder.header("Content-Type", contentType);
		}
		return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
	}

	private void assertUnifiedBody(String body) {
		JsonNode node = json.readTree(body);
		assertThat(node.has("message")).as("message がある: %s", body).isTrue();
		assertThat(node.get("message").asText()).isNotBlank();
		assertThat(node.get("errors").isArray()).isTrue();
		for (String standardKey : new String[] { "timestamp", "path", "trace", "status", "error" }) {
			assertThat(node.has(standardKey)).as("標準の形のキー %s を含まない: %s", standardKey, body).isFalse();
		}
	}

	@Test
	@DisplayName("存在しない URL → 404")
	void unknownUrl() throws Exception {
		HttpResponse<String> response = send("GET", "/api/nothing", null, null);

		assertThat(response.statusCode()).isEqualTo(404);
		assertUnifiedBody(response.body());
	}

	@Test
	@DisplayName("/error を直接開く → 404（壊れたステータス 999 ではない）")
	void errorEndpointDirect() throws Exception {
		HttpResponse<String> response = send("GET", "/error", null, null);

		assertThat(response.statusCode()).isEqualTo(404);
		assertUnifiedBody(response.body());
	}

	@Test
	@DisplayName("Content-Type が JSON でない → 415")
	void unsupportedMediaType() throws Exception {
		HttpResponse<String> response = send("POST", "/api/cards", "text/plain", "x");

		assertThat(response.statusCode()).isEqualTo(415);
		assertUnifiedBody(response.body());
	}

	@Test
	@DisplayName("multipart で送る → 415 などの 4xx（500 にならない）")
	void multipart() throws Exception {
		HttpResponse<String> response = send("POST", "/api/cards", "multipart/form-data; boundary=xyz",
				"--xyz\r\nContent-Disposition: form-data; name=\"title\"\r\n\r\nx\r\n--xyz--\r\n");

		assertThat(response.statusCode()).isBetween(400, 499);
		assertUnifiedBody(response.body());
	}

	@Test
	@DisplayName("使えないメソッド → 405")
	void methodNotAllowed() throws Exception {
		HttpResponse<String> response = send("DELETE", "/api/cards", null, null);

		assertThat(response.statusCode()).isEqualTo(405);
		assertUnifiedBody(response.body());
	}
}
