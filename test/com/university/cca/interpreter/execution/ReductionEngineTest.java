package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.parse;
import static com.university.cca.interpreter.InterpreterRunner.run;
import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.university.cca.interpreter.output.CcaOutput;

/**
 * Tests for restriction, replication, the order of the steps and the displayed trace.
 */
class ReductionEngineTest {

	@Test
	void programWithoutStepsWritesNothing() {
		assertEquals("", run("a[ 0 ] | b[ recv(x).0 ]"));
	}

	@Test
	void restrictedNamesAreUnique() {
		assertEquals(
			List.of("Local: root ===(n$0)===> root", "Local: root ===(n$1)===> root"),
			steps("new n send(n).0 | new n send(n).0 | recv(x).recv(y).0"));
	}

	@Test
	void restrictedNameDiffersFromFreeName() {
		assertEquals(List.of(), steps("a[ new n in n.0 ] | n[ 0 ]"));
	}

	@Test
	void restrictedNameCanBeSent() {
		assertEquals(
			List.of("Sibling to sibling: a ===(n$0)===> b", "Sibling to sibling: b ===(k)===> n$0"),
			steps("new n { a[ ::send(n).0 ] | b[ ::recv(x).x::send(k).0 ] | n[ b::recv(y).0 ] }"));
	}

	@Test
	void copiesOfAbstractionHaveTheirOwnNames() {
		assertEquals(
			List.of("Local: root ===(n$3)===> root", "Local: root ===(n$4)===> root"),
			steps("proc f() new n send(n).0 | f().0 | f().0 | recv(x).0 | recv(x).0").subList(2, 4));
	}

	@Test
	void replicationReceivesEachMessage() {
		assertEquals(
			List.of("Local: root ===(a)===> root", "Local: root ===(b)===> root", "Local: root ===(c)===> root"),
			steps("!recv(x).0 | send(a).send(b).send(c).0"));
	}

	@Test
	void replicatedAmbientsReceiveTheirOwnMessage() {
		assertEquals(
			List.of("Parent to child: root ===(a)===> s", "Parent to child: root ===(b)===> s"),
			steps("!s[ @recv(x).0 ] | s#send(a).s#send(b).0"));
	}

	@Test
	void replicationInsideReplicationIsCopied() {
		assertEquals(
			List.of("Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("!recv(x).!recv(y).0 | send(a).send(b).0"));
	}

	@Test
	void replicatedRestrictionEnds() {
		assertEquals(List.of(), steps("!new n send(n).0"));
		assertEquals(List.of(), steps("!new n new m a[ send(n).0 ]"));
		assertEquals(List.of(), steps("!new n 0"));
	}

	@Test
	void replicatedRestrictionGivesNewNameToEachCopy() {
		assertEquals(
			List.of("Local: root ===(n$3)===> root", "Local: root ===(n$4)===> root"),
			steps("!new n send(n).0 | recv(x).recv(y).0"));
	}

	@Test
	void replicatedAmbientWithRestrictionHasOneWaitingCopy() {
		assertEquals(
			List.of("Parent to child: root ===(a)===> s", "Parent to child: root ===(b)===> s"),
			steps("!s[ new n @recv(x).0 ] | s#send(a).s#send(b).0"));
	}

	@Test
	void manyRestrictionsDoNotOverflowStack() {
		assertEquals(List.of(), steps("new n ".repeat(500) + "0 | " + "new n 0 | ".repeat(500) + "0"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"a[ !::send(m).0 ] | b[ !::recv(x).0 ]",
		"!f().0 | proc f() 0"
	})
	void stopsEndlessProgramAfterTimeout(String code) {
		ReductionEngine engine = new ReductionEngine(
			parse(code), new CcaOutput(), new ExecutionLimit(Duration.ofMillis(200), Integer.MAX_VALUE));

		ExecutionLimitException exception = assertThrows(ExecutionLimitException.class, engine::run);
		assertTrue(exception.getMessage().contains("timed out"));
	}

	@Test
	void stopsLongSearchAfterTimeout() {
		String code = "find a,b,c,d,e,f,g,h,i,j : false for 0 | k[ 0 ] | l[ 0 ] | m[ 0 ]";
		ReductionEngine engine = new ReductionEngine(
			parse(code), new CcaOutput(), new ExecutionLimit(Duration.ofMillis(200), Integer.MAX_VALUE));

		assertThrows(ExecutionLimitException.class, engine::run);
	}

	@Test
	void stopsProgramWithTooMuchOutput() {
		CcaOutput output = new CcaOutput();
		ReductionEngine engine = new ReductionEngine(
			parse("a[ !::send(m).0 ] | b[ !::recv(x).0 ]"), output,
			new ExecutionLimit(Duration.ofMinutes(1), 1000));

		ExecutionLimitException exception = assertThrows(ExecutionLimitException.class, engine::run);
		assertTrue(exception.getMessage().contains("longer than 1000 characters"));
		assertTrue(output.length() < 1200);
	}

	@Test
	void replicationWaitsForGuard() {
		assertEquals(
			List.of("ambient \"b\" moves into ambient \"a\"", "Local: root ===(m)===> root"),
			steps("<a[ b[true] ]> !recv(x).0 | send(m).0 | a[ 0 ] | b[ in a.0 ]"));
	}

	@Test
	void outerAmbientIsExecutedFirst() {
		assertEquals(
			List.of("Local: root ===(p)===> root", "Local: a ===(q)===> a"),
			steps("a[ send(q).0 | recv(x).0 ] | send(p).0 | recv(x).0"));
	}

	@Test
	void capabilityIsFollowedByAmbientAndBlock() {
		assertEquals(
			List.of("Local: root ===(m)===> root", "Sibling to sibling: a ===(k)===> b"),
			steps("send(m).a[ ::send(k).0 ] | recv(x).{ b[ ::recv(y).0 ] | 0 }"));
	}

	@Test
	void displaysCongruence() {
		assertEquals("""
			<--->  {replication}
			--->  {Local: root ===(a)===> root}
			<--->  {replication}
			<--->  {renaming of a restricted name: n to n$1}
			""",
			run("""
				BEGIN_DECLS
					display congruence
				END_DECLS
				!recv(x).0 | send(a).0 | new n 0"""));
	}

	@Test
	void displaysCodeAfterEachStep() {
		assertEquals(String.join("\n",
			"--->  {Sibling to sibling: a ===(m)===> b}",
			" ",
			" BEGIN_DECLS",
			"",
			"",
			" END_DECLS",
			" ",
			"      a[ 0 ]",
			"   | ",
			"      b[ send(m).0 ] ",
			"",
			""),
			run("""
				BEGIN_DECLS
					display code
				END_DECLS
				a[ ::send(m).0 ] | b[ ::recv(x).send(x).0 ]"""));
	}
}
