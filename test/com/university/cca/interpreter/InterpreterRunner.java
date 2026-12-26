package com.university.cca.interpreter;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.university.cca.interpreter.execution.ReductionEngine;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.output.CcaOutput;
import com.university.cca.interpreter.parser.CcaProgramParser;
import com.university.cca.interpreter.parser.ParseException;

/**
 * Runs ccaPL programs that the tests give as text.
 */
public final class InterpreterRunner {

	private InterpreterRunner() {
		// Prevent creating an object of type InterpreterRunner class
	}

	/**
	 * Parses a program that has no syntax errors.
	 */
	public static Program parse(String code) {
		return parse(code, new CcaOutput());
	}

	public static Program parse(String code, CcaOutput output) {
		try {
			return CcaProgramParser.parse(new ByteArrayInputStream(code.getBytes(StandardCharsets.UTF_8)), output);
		} catch (ParseException e) {
			throw new AssertionError("The program of the test has a syntax error.", e);
		}
	}

	/**
	 * Executes a program and returns everything that the execution writes.
	 */
	public static String run(String code) {
		CcaOutput output = new CcaOutput();
		run(code, output);
		return output.getOutput();
	}

	public static void run(String code, CcaOutput output) {
		new ReductionEngine(parse(code, output), output).run();
	}

	/**
	 * Executes a program and returns the descriptions of its steps.
	 */
	public static List<String> steps(String code) {
		return run(code).lines()
			.filter(line -> line.contains("--->"))
			.map(line -> line.substring(line.indexOf('{') + 1, line.lastIndexOf('}')))
			.toList();
	}
}
