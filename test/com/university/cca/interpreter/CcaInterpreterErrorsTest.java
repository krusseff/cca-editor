package com.university.cca.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.university.cca.interpreter.CcaInterpreter.ExecutionResult;
import com.university.cca.interpreter.execution.ExecutionLimit;

/**
 * Tests for the text that the user sees when a program cannot be executed, and for repeated executions.
 */
class CcaInterpreterErrorsTest {

	@TempDir
	private Path folder;

	private Path file;

	@BeforeEach
	void setUp() {
		file = folder.resolve("model.cca");
	}

	private ExecutionResult execute(String code) throws IOException {
		Files.writeString(file, code);
		return CcaInterpreter.executeWithResult(file.toString());
	}

	@Test
	void writesCompleteTrace() throws IOException {
		ExecutionResult result = execute("a[ ::send(m).0 ] | b[ ::recv(x).0 ]");

		assertTrue(result.isSuccess());
		assertEquals("""
			     ******************************************
			     **                                      **
			     **                                      **
			     **    CCA Interpreter version 2.1       **
			     **    Rusev Edition                     **
			     **                                      **
			     **    Konstantin Rusev (2027)           **
			     **    Based on ccaPL 2.0 by F. Siewe    **
			     **                                      **
			     ******************************************

			CCA Parser Version 2.1:  Reading from file %s . . .
			CCA Parser Version 2.1:  CCA program parsed successfully.


			--->  {Sibling to sibling: a ===(m)===> b}
			""".formatted(file), result.getOutput());
	}

	@Test
	void displaysProgramBeforeExecution() throws IOException {
		ExecutionResult result = execute("BEGIN_DECLS display code END_DECLS a[ 0 ]");

		assertTrue(result.getOutput().endsWith("parsed successfully.\n \n BEGIN_DECLS\n\n\n END_DECLS\n \n      a[ 0 ] \n\n"));
	}

	@Test
	void reportsSyntaxError() throws IOException {
		ExecutionResult result = execute("a[ send(x).0");

		assertFalse(result.isSuccess());
		assertTrue(result.getErrorMessage().startsWith("Parse error: Encountered \"<EOF>\" at line 1, column 12."));
		assertTrue(result.getOutput().contains("CCA Parser Version 2.1:  Encountered errors during parse.\nEncountered"));
	}

	@Test
	void reportsLexicalError() throws IOException {
		ExecutionResult result = execute("a[ % ]");

		assertFalse(result.isSuccess());
		assertTrue(result.getErrorMessage().startsWith("Lexical error: Lexical error at line 1, column 4."));
		assertTrue(result.getOutput().contains("CCA Parser Version 2.1:  Lexical error.\n"));
	}

	@Test
	void keepsOutputBeforeInterpreterError() throws IOException {
		ExecutionResult result = execute(
			"send(a).f().send(c).0 | recv(x).0 | proc f() { send(a).0 | send(b).0 }");

		assertFalse(result.isSuccess());
		assertEquals("CCA interpreter error", result.getErrorMessage());
		assertTrue(result.getOutput().contains("--->  {Local: root ===(a)===> root}\n\nERROR: a call to"));
	}

	@Test
	void missingFileHasNoOutput() {
		ExecutionResult result = CcaInterpreter.executeWithResult(folder.resolve("missing.cca").toString());

		assertFalse(result.isSuccess());
		assertFalse(result.hasOutput());
		assertTrue(result.getErrorMessage().startsWith("Unexpected error: "));
	}

	@Test
	void endlessProgramIsStoppedAndKeepsBeginningOfOutput() throws IOException {
		Files.writeString(file, "a[ !::send(m).0 ] | b[ !::recv(x).0 ]");

		ExecutionResult result = CcaInterpreter.executeWithResult(
			file.toString(), new ExecutionLimit(Duration.ofSeconds(20), 1_500_000));

		assertFalse(result.isSuccess());
		assertTrue(result.getErrorMessage().contains("was stopped because its output is longer"));
		assertEquals(1_000_000, result.getOutput().length());
		assertTrue(execute("a[ 0 ]").isSuccess());
	}

	@Test
	void repeatedExecutionGivesSameOutput() throws IOException {
		String code = "BEGIN_DECLS display congruence END_DECLS new n send(n).0 | !recv(x).0";

		String first = execute(code).getOutput();
		execute("a[ |");

		assertEquals(first, execute(code).getOutput());
	}
}
