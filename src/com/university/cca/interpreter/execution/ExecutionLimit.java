package com.university.cca.interpreter.execution;

import java.time.Duration;

import com.university.cca.interpreter.output.CcaOutput;

/**
 * Stops programs that do not end. The time is measured from the creation of the limit.
 */
public class ExecutionLimit {

	private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

	/** Protects the memory of the application, because an endless program writes several MB per second. */
	private static final int DEFAULT_MAX_OUTPUT_LENGTH = 10_000_000;

	private final Duration timeout;
	private final int maxOutputLength;
	private final long start = System.nanoTime();

	public ExecutionLimit(Duration timeout, int maxOutputLength) {
		this.timeout = timeout;
		this.maxOutputLength = maxOutputLength;
	}

	public static ExecutionLimit createDefault() {
		return new ExecutionLimit(DEFAULT_TIMEOUT, DEFAULT_MAX_OUTPUT_LENGTH);
	}

	/**
	 * Checks whether the program may continue.
	 *
	 * @throws ExecutionLimitException if the program has reached one of the limits
	 */
	void check(CcaOutput output) {
		if (System.nanoTime() - start > timeout.toNanos()) {
			throw new ExecutionLimitException(
				"CCA scenario execution timed out after " + timeout.toSeconds() + " seconds.\n"
				+ "The scenario may contain infinite loops or too many reduction steps.\n"
				+ "If the output is long, only its beginning is shown.");
		}
		if (output.length() > maxOutputLength) {
			throw new ExecutionLimitException(
				"CCA scenario execution was stopped because its output is longer than "
				+ maxOutputLength + " characters.\n"
				+ "The scenario may contain infinite loops or too many reduction steps.\n"
				+ "Only the beginning of the output is shown.");
		}
	}
}
