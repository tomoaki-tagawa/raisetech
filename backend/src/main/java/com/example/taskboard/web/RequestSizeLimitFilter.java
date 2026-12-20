package com.example.taskboard.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * リクエストの本文が大きすぎるものを、読み込む前に止める係。
 * このアプリが受け取る JSON は、いちばん大きくても数 KB（説明は500文字まで）。
 * 上限がないと、巨大な本文を全部メモリに読み込んでしまう。
 * <ul>
 * <li>Content-Length が上限より大きい → 本文を読まずに 413 を返す</li>
 * <li>Content-Length がない（分割送信）→ 読んだ量を数え、上限を超えたら読み込みを打ち切る（結果は 400）</li>
 * </ul>
 */
@Component
public class RequestSizeLimitFilter extends OncePerRequestFilter {

	// 16 KB。説明500文字を、すべて「バックスラッシュ + u + 4桁」の形で送っても、約 6 KB に収まる
	static final long MAX_BYTES = 16 * 1024;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getContentLengthLong() > MAX_BYTES) {
			response.setStatus(413);
			response.setHeader("Connection", "close");
			response.setContentType("application/json;charset=UTF-8");
			response.getWriter().write("{\"message\":\"送られた内容が大きすぎます\",\"errors\":[]}");
			return;
		}
		chain.doFilter(new LimitedRequest(request), response);
	}

	// 読んだ量を数えて、上限を超えたら IOException にする
	private static class LimitedRequest extends HttpServletRequestWrapper {

		private ServletInputStream stream;

		LimitedRequest(HttpServletRequest request) {
			super(request);
		}

		@Override
		public ServletInputStream getInputStream() throws IOException {
			if (stream == null) {
				stream = new LimitedInputStream(super.getInputStream());
			}
			return stream;
		}

		@Override
		public BufferedReader getReader() throws IOException {
			String name = getCharacterEncoding();
			Charset charset = name != null ? Charset.forName(name) : StandardCharsets.UTF_8;
			return new BufferedReader(new InputStreamReader(getInputStream(), charset));
		}
	}

	private static class LimitedInputStream extends ServletInputStream {

		private final ServletInputStream delegate;
		private long count;

		LimitedInputStream(ServletInputStream delegate) {
			this.delegate = delegate;
		}

		private void add(long n) throws IOException {
			if (n > 0) {
				count += n;
				if (count > MAX_BYTES) {
					throw new IOException("リクエストの本文が大きすぎます（上限 " + MAX_BYTES + " バイト）");
				}
			}
		}

		@Override
		public int read() throws IOException {
			int b = delegate.read();
			if (b != -1) {
				add(1);
			}
			return b;
		}

		@Override
		public int read(byte[] buffer, int off, int len) throws IOException {
			int n = delegate.read(buffer, off, len);
			add(n);
			return n;
		}

		@Override
		public boolean isFinished() {
			return delegate.isFinished();
		}

		@Override
		public boolean isReady() {
			return delegate.isReady();
		}

		@Override
		public void setReadListener(ReadListener listener) {
			delegate.setReadListener(listener);
		}
	}
}
