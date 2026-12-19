package com.example.taskboard.card;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * エラーを、画面が読める JSON（400）にそろえる係。
 * 入力が正しいかどうかの判定は、ここではしない（CreateCardRequest のルールで Spring Boot が行う）。
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	// 入力のルール違反（必須・文字数・決まった値）
	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleValidation(MethodArgumentNotValidException e) {
		List<FieldError> errors = e.getBindingResult().getFieldErrors().stream()
				.map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
				.toList();
		return new ErrorResponse("入力内容を確認してください", errors);
	}

	// JSON が壊れている、日付の書式が違う、など
	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleNotReadable(HttpMessageNotReadableException e) {
		return new ErrorResponse("送られた内容を読み取れませんでした。形式（日付は YYYY-MM-DD など）を確認してください", List.of());
	}

	// そのカードがない（削除など）
	@ExceptionHandler(CardNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ErrorResponse handleNotFound(CardNotFoundException e) {
		return new ErrorResponse("カードが見つかりません", List.of());
	}

	// URL の列の指定が todo / doing / done 以外（例：/api/columns/xxx/sort）
	@ExceptionHandler(InvalidColumnException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleInvalidColumn(InvalidColumnException e) {
		return new ErrorResponse("列は todo / doing / done のどれかにしてください", List.of());
	}

	// URL の id が数字でない（例：/api/cards/abc）
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException e) {
		return new ErrorResponse("id は数字で指定してください", List.of());
	}

	// 返す JSON： { "message": "...", "errors": [ { "field": "...", "message": "..." } ] }
	public record ErrorResponse(String message, List<FieldError> errors) {
	}

	public record FieldError(String field, String message) {
	}
}
