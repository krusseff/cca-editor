package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for <code>in</code>, <code>out</code> and <code>del</code>.
 */
class MobilityRuleTest {

	@Test
	void entersSibling() {
		assertEquals(
			List.of("ambient \"a\" moves into ambient \"b\"", "Child to parent: a ===(m)===> b"),
			steps("a[ in b.@send(m).0 ] | b[ #recv(x).0 ]"));
	}

	@Test
	void leavesParent() {
		assertEquals(
			List.of("ambient \"c\" moves out of ambient \"b\"", "ambient \"c\" moves out of ambient \"a\""),
			steps("a[ b[ c[ out.out.0 ] ] ]"));
	}

	@Test
	void movesWithItsContent() {
		assertEquals(
			List.of("ambient \"a\" moves into ambient \"b\"", "Child to parent: c ===(m)===> a"),
			steps("a[ in b.#recv(x).0 | c[ @send(m).0 ] ] | b[ 0 ]"));
	}

	@Test
	void deletesEmptyChild() {
		assertEquals(
			List.of("delete ambient \"b\" in ambient \"a\"", "Local: a ===(m)===> a"),
			steps("a[ del b.send(m).0 | b[ 0 ] | recv(x).0 ]"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"a[ out.0 ]",
		"out.0",
		"in a.0 | a[ 0 ]",
		"a[ in c.0 ] | b[ 0 ]",
		"a[ in a.0 ]",
		"del a.0",
		"del a.0 | b[ 0 ]",
		"del a.0 | a[ send(x).0 ]",
		"del a.0 | a[ b[ 0 ] ]",
		"del a.0 | a[ proc f() 0 ]",
		"a[ <false> in b.0 ] | b[ 0 ]"
	})
	void ignoresImpossibleMove(String code) {
		assertEquals(List.of(), steps(code));
	}
}
