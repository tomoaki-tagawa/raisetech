package com.example.taskboard.card;

/**
 * 列の指定（URL の todo / doing / done）が正しくない、ということを表す例外。
 * ApiExceptionHandler が受け取って、400 の JSON にする。
 */
public class InvalidColumnException extends RuntimeException {

	public InvalidColumnException(String status) {
		super("列の指定が正しくありません: " + status);
	}
}
