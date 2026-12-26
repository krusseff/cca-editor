package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.run;
import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.university.cca.interpreter.CcaException;
import com.university.cca.interpreter.output.CcaOutput;

/**
 * Tests for calls to process abstractions.
 */
class AbstractionCallRuleTest {

	private static final String LOCAL_CALL = "local call to the abstraction \"f\" in the ambient \"root\"";

	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
		"proc f(x) 0 | f(m).0;            local call to the abstraction \"f\" in the ambient \"root\"",
		"a[ proc f(x) 0 | b[ @f(m).0 ] ];  call to the abstraction \"a@f\" in the ambient \"b\"",
		"a[ proc f(x) 0 | b[ a@f(m).0 ] ]; call to the abstraction \"a@f\" in the ambient \"b\"",
		"a[ proc f(x) 0 ] | #f(m).0;       call to the abstraction \"a#f\" in the ambient \"root\"",
		"a[ proc f(x) 0 ] | a#f(m).0;      call to the abstraction \"a#f\" in the ambient \"root\"",
		"a[ proc f(x) 0 ] | b[ ::f(m).0 ]; call to the abstraction \"a::f\" in the ambient \"b\"",
		"a[ proc f(x) 0 ] | b[ a::f(m).0 ]; call to the abstraction \"a::f\" in the ambient \"b\""
	})
	void callsAbstraction(String code, String step) {
		assertEquals(List.of(step), steps(code));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"f(m).0",
		"proc f(x) 0 | g(m).0",
		"proc f(x) 0 | f(m,k).0",
		"proc f(x) 0 | <false> f(m).0",
		"a[ proc f(x) 0 ] | b#f(m).0",
		"@f(m).0 | ::f(m).0"
	})
	void ignoresCallWithoutFittingAbstraction(String code) {
		assertEquals(List.of(), steps(code));
	}

	@Test
	void passesArguments() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(b,a)===> root"),
			steps("proc f(x,y) send(y,x).0 | f(a,b).0 | recv(u,v).0"));
	}

	@Test
	void abstractionCanBeCalledMoreThanOnce() {
		assertEquals(
			List.of(LOCAL_CALL, LOCAL_CALL, "Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("proc f(x) send(x).0 | f(a).0 | f(b).0 | recv(x).recv(y).0"));
	}

	@Test
	void continuationFollowsBody() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("proc f() send(a).0 | f().send(b).0 | recv(x).recv(y).0"));
	}

	@Test
	void continuationFollowsProcessInBlock() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("proc f() { send(a).0 } | f().send(b).0 | recv(x).recv(y).0"));
	}

	@Test
	void continuationFollowsEmptyBody() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(b)===> root"),
			steps("proc f() 0 | f().send(b).0 | recv(x).0"));
	}

	@Test
	void continuationFollowsEmptyBlock() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(b)===> root"),
			steps("proc f() { 0 } | f().send(b).0 | recv(x).0"));
	}

	@Test
	void ambientInBodyIsKeptBeforeContinuation() {
		assertEquals(
			List.of(LOCAL_CALL, "delete ambient \"b\" in ambient \"root\""),
			steps("proc f() b[ 0 ] | f().del b.0"));
	}

	@Test
	void abstractionInBodyIsKeptBeforeContinuation() {
		assertEquals(
			List.of(LOCAL_CALL, "local call to the abstraction \"g\" in the ambient \"root\""),
			steps("proc f() proc g() 0 | f().g().0"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"{ { send(a).0 } }",
		"{ { { send(a).0 } } }",
		"send(a).{ 0 }",
		"{ send(a).{ 0 } }"
	})
	void continuationFollowsNestedBlocks(String body) {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("proc f() " + body + " | f().send(b).0 | recv(x).recv(y).0"));
	}

	@Test
	void continuationFollowsBlockAndAmbientAtEndOfBody() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(a)===> root", "delete ambient \"b\" in ambient \"root\""),
			steps("proc f() send(a).{ { b[ 0 ] } } | f().del b.0 | recv(x).0"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"{ { send(a).0 | send(b).0 } }",
		"send(a).{ send(b).0 | b[ 0 ] }"
	})
	void rejectsContinuationAfterParallelBlock(String body) {
		assertThrows(CcaException.class, () -> run("proc f() " + body + " | f().send(c).0"));
	}

	@Test
	void parallelBodyIsAddedToCaller() {
		assertEquals(
			List.of(LOCAL_CALL, "Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("proc f() { send(a).0 | send(b).0 } | f().0 | recv(x).0 | recv(x).0"));
	}

	/**
	 * The message is part of the interpreter's output, so its original spelling is kept.
	 */
	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
		"proc f() { send(a).0 | send(b).0 } | f().send(c).0;             prcess",
		"a[ proc f() { send(a).0 | send(b).0 } | b[ @f().send(c).0 ] ];   prcess",
		"a[ proc f() { send(a).0 | send(b).0 } | b[ a@f().send(c).0 ] ];  process"
	})
	void rejectsContinuationAfterParallelBody(String code, String word) {
		CcaOutput output = new CcaOutput();

		CcaException exception = assertThrows(CcaException.class, () -> run(code, output));

		assertEquals("CCA interpreter error", exception.getMessage());
		assertEquals("\nERROR: a call to the " + word + " abstraction  \"f\" cannot have a continuation.\n"
			+ " This process abstraction contains parallel components.\n", output.getOutput());
	}
}
