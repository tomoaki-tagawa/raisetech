package com.example.taskboard.web;

import java.util.List;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.taskboard.card.ApiExceptionHandler;
import com.example.taskboard.card.ApiExceptionHandler.ErrorResponse;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * コントローラーに届く前・外で起きたエラー（Tomcat が弾く不正な URL など）を、{ message, errors } の形で返す係。
 * 標準の /error の代わりに置く（ErrorController を実装した Bean があると、Spring Boot 標準のものは使われない）。
 * ApiExceptionHandler が扱えるのは、コントローラーまで届いた例外だけなので、その外側を受け持つ。
 */
@RestController
public class ApiErrorController implements ErrorController {

	@RequestMapping("/error")
	public ResponseEntity<ErrorResponse> error(HttpServletRequest request) {
		// Tomcat が、エラーのステータスを入れてくれている。/error を直接開いたときは入っていないので、404 にする
		Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		int status = code instanceof Integer value && value >= 400 && value < 600 ? value : 404;
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
				.body(new ErrorResponse(ApiExceptionHandler.messageFor(status), List.of()));
	}
}
