package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests for <code>find ... : ... for ...</code>.
 */
class VariableSearchTest {

	@Test
	void bindsOneVariable() {
		assertEquals(
			List.of("binding: x -> b", "Local: root ===(b)===> root"),
			steps("find x : a[ x[true] | true ] for send(x).0 | recv(y).0 | a[ b[0] ]"));
	}

	@Test
	void bindsSeveralVariables() {
		assertEquals(
			List.of("binding: x -> c, y -> b", "Local: root ===(c,b)===> root"),
			steps("find x,y : a[ x[true] | y[true] ] for send(x,y).0 | recv(u,v).0 | a[ b[0] | c[0] ]"));
	}

	@Test
	void waitsUntilConditionCanHold() {
		assertEquals(
			List.of("ambient \"b\" moves into ambient \"a\"", "binding: x -> b"),
			steps("find x : a[ x[true] ] for 0 | a[ 0 ] | b[ in a.0 ]"));
	}

	@Test
	void doesNotContinueWithoutBinding() {
		assertEquals(List.of(), steps("find x : a[ x[true] ] for send(x).0 | recv(y).0 | a[ 0 ]"));
	}

	@Test
	void searchWithoutVariablesChecksCondition() {
		assertEquals(List.of("binding: "), steps("find : a[true] for 0 | a[ 0 ]"));
	}
}
