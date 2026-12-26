package com.university.cca.interpreter.execution;

import com.university.cca.interpreter.CcaException;

/**
 * Thrown when a program is stopped because it runs for too long or writes too much output.
 */
public class ExecutionLimitException extends CcaException {

	private static final long serialVersionUID = 1L;

	public ExecutionLimitException(String message) {
		super(message);
	}
}
