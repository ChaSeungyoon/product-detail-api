package com.chaseungyoon.productdetail.common;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * 금액에 원 미만이 없어야 한다는 검증 애너테이션. ({@code null}은 통과하므로 필요하면 {@code @NotNull}을 함께 쓴다)
 *
 * <p>59000.00처럼 scale만 있는 값은 허용하고, 59000.50은 거부한다. 판단은 {@link WonAmounts#isWholeWon}에 맡긴다.</p>
 */
@Documented
@Constraint(validatedBy = WholeWonValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface WholeWon {

	String message() default "원 미만 금액은 입력할 수 없습니다.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
