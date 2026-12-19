package com.example.taskboard.card;

/**
 * 指定した id のカードがない、ということを表す例外。
 * ApiExceptionHandler が受け取って、404 の JSON にする。
 */
public class CardNotFoundException extends RuntimeException {

	public CardNotFoundException(Long id) {
		super("カード " + id + " が見つかりません");
	}
}
