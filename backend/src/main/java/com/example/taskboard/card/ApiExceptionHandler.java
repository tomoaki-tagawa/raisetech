package com.example.taskboard.card;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.Nullable;
import org.springframework.beans.TypeMismatchException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * エラーを、いつも同じ形の JSON（{ message, errors }）にそろえる係。
 * <p>
 * ResponseEntityExceptionHandler は、Spring が用意した「よくある例外（メソッド違い 405、形式違い 415、URL なし 404 など）を
 * まとめて扱う土台」。そのままだと Spring 標準の形で返すので、出口（handleExceptionInternal）を上書きして、
 * すべてこのアプリの形に変換している。コントローラーの外で起きるエラー（/error）は、web/ApiErrorController が同じ形で返す。
 * 入力が正しいかどうかの判定は、ここではしない（CreateCardRequest のルールで Spring Boot が行う）。
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	// 入力のルール違反（必須・文字数・決まった値）
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		List<FieldError> errors = e.getBindingResult().getFieldErrors().stream()
				.map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
				.toList();
		return json(HttpStatus.BAD_REQUEST, headers, new ErrorResponse("入力内容を確認してください", errors));
	}

	// JSON が壊れている、日付の書式が違う、など
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		return json(HttpStatus.BAD_REQUEST, headers,
				new ErrorResponse("送られた内容を読み取れませんでした。形式（日付は YYYY-MM-DD など）を確認してください", List.of()));
	}

	// URL の id が数字でない（例：/api/cards/abc）
	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		return json(HttpStatus.BAD_REQUEST, headers, new ErrorResponse("id は数字で指定してください", List.of()));
	}

	// そのほかの Spring 標準の例外（405・415・406・URL なしの 404 など）は、ここを通る。
	// 土台が作る標準の形（body）は使わず、ステータスに合う日本語のメッセージで作り直す
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception e, @Nullable Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		return json(status, headers, new ErrorResponse(messageFor(status.value()), List.of()));
	}

	// そのカードがない（削除など）
	@ExceptionHandler(CardNotFoundException.class)
	public ResponseEntity<Object> handleNotFound(CardNotFoundException e) {
		return json(HttpStatus.NOT_FOUND, HttpHeaders.EMPTY, new ErrorResponse("カードが見つかりません", List.of()));
	}

	// URL の列の指定が todo / doing / done 以外（例：/api/columns/xxx/sort）
	@ExceptionHandler(InvalidColumnException.class)
	public ResponseEntity<Object> handleInvalidColumn(InvalidColumnException e) {
		return json(HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY,
				new ErrorResponse("列は todo / doing / done のどれかにしてください", List.of()));
	}

	// 最後の受け皿：想定外の失敗（バグ・DB の障害など）。
	// 例外の中身（SQL・クラス名など）は、外に見せない。ログにだけ残す
	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleUnexpected(Exception e) {
		log.error("想定外のエラーが起きました", e);
		return json(HttpStatus.INTERNAL_SERVER_ERROR, HttpHeaders.EMPTY, new ErrorResponse(messageFor(500), List.of()));
	}

	// ステータスに合う、利用者向けのメッセージ。コントローラーの外のエラー（ApiErrorController）も、これを使う
	public static String messageFor(int status) {
		return switch (status) {
			case 404 -> "URL が見つかりません";
			case 405 -> "この URL では、そのメソッドは使えません";
			case 406 -> "返せる形式（JSON）で受け取ってください";
			case 415 -> "送る形式が違います（application/json で送ってください）";
			default -> status >= 500 ? "サーバーでエラーが起きました" : "リクエストを処理できませんでした";
		};
	}

	// 本文は、Accept に関わらず、いつも JSON で返す
	private static ResponseEntity<Object> json(HttpStatusCode status, HttpHeaders headers, ErrorResponse body) {
		return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_JSON).body(body);
	}

	// 返す JSON： { "message": "...", "errors": [ { "field": "...", "message": "..." } ] }
	public record ErrorResponse(String message, List<FieldError> errors) {
	}

	public record FieldError(String field, String message) {
	}
}
