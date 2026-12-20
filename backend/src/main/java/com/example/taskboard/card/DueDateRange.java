package com.example.taskboard.card;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.time.LocalDate;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.CONSTRUCTOR;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * 期限（dueDate）を、常識的な範囲（2000-01-01 〜 2100-12-31）に限る、という入力のルール。
 * 範囲を決めないと、極端な日付（例：+999999999-01-01）で PostgreSQL が拒否して 500 になる。
 * null（期限なし）は、ここでは検査しない（許可する）。
 */
@Documented
@Constraint(validatedBy = DueDateRange.Validator.class)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Retention(RUNTIME)
public @interface DueDateRange {

	String message() default "期限は 2000-01-01 〜 2100-12-31 の範囲で指定してください";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<DueDateRange, LocalDate> {

		private static final LocalDate MIN = LocalDate.of(2000, 1, 1);
		private static final LocalDate MAX = LocalDate.of(2100, 12, 31);

		@Override
		public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
			return value == null || (!value.isBefore(MIN) && !value.isAfter(MAX));
		}
	}
}
