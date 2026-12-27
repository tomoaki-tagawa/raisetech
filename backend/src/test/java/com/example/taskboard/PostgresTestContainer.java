package com.example.taskboard;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * テスト専用の使い捨て PostgreSQL（Docker）を起動する設定。
 * docker-compose.yml と同じ postgres:18。ポートは毎回ランダムなので、あなたの本物の DB（5432）には触れない。
 * @ServiceConnection により、Spring が自動でこのコンテナにつなぐ（application.yml の接続先は使われない）。
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestContainer {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:18");
	}
}
