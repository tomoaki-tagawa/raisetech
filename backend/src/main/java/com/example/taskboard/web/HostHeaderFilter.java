package com.example.taskboard.web;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Host ヘッダーが、許可した名前（localhost など）でないリクエストを、403 で止める係。
 * <p>
 * このアプリにはログインがなく、「自分の PC だけ（127.0.0.1）」で動かすことが唯一の守りになっている。
 * ところが、悪意あるサイトが自分のドメインを一時的に 127.0.0.1 に向けると（DNS リバインディング）、
 * あなたのブラウザから、そのサイトのページがこの API を読み書きできてしまう。
 * このとき Host ヘッダーは、悪意あるサイトのドメインのままなので、許可リストにない Host を断れば防げる。
 * ポート番号は問わない（Vite 経由の localhost:5173 も通す）。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class HostHeaderFilter extends OncePerRequestFilter {

	private final Set<String> allowedHosts;

	// application.yml の app.allowed-hosts（カンマ区切り）
	public HostHeaderFilter(@Value("${app.allowed-hosts}") List<String> allowedHosts) {
		this.allowedHosts = allowedHosts.stream()
				.map(host -> host.trim().toLowerCase(Locale.ROOT))
				.collect(Collectors.toUnmodifiableSet());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		// Host ヘッダーから、ポートを除いた名前（IPv6 は [::1] の形）
		String host = request.getServerName();
		if (host == null || !allowedHosts.contains(host.toLowerCase(Locale.ROOT))) {
			response.setStatus(HttpServletResponse.SC_FORBIDDEN);
			response.setContentType("application/json;charset=UTF-8");
			response.getWriter().write("{\"message\":\"許可されていない Host です\",\"errors\":[]}");
			return;
		}
		chain.doFilter(request, response);
	}
}
