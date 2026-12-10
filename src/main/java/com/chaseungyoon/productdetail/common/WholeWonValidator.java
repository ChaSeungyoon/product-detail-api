package com.chaseungyoon.productdetail.common;

import java.math.BigDecimal;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * {@link WholeWon} 검증기.
 */
public class WholeWonValidator implements ConstraintValidator<WholeWon, BigDecimal> {

	@Override
	public boolean isValid(BigDecimal value, ConstraintValidatorContext context) {
		return value == null || WonAmounts.isWholeWon(value);
	}

}
