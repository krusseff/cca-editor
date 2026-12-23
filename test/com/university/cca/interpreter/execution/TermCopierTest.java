package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests for the copies that replications and calls to abstractions make.
 */
class TermCopierTest {

	private static final String CALL_F = "local call to the abstraction \"f\" in the ambient \"root\"";
	private static final String CALL_G = "local call to the abstraction \"g\" in the ambient \"root\"";

	@Test
	void guardOfCopyUsesArguments() {
		assertEquals(
			List.of(CALL_F, CALL_F, "Local: root ===(b)===> root"),
			steps("proc f(x) <not (x = a) or next (x[true])> send(x).0 | f(a).0 | f(b).0 | recv(y).recv(z).0"));
	}

	@Test
	void copiesOfAmbientsAndBlocksUseReceivedName() {
		assertEquals(
			List.of(
				"Local: root ===(a)===> root",
				"Local: root ===(b)===> root",
				"Parent to child: root ===(k)===> a",
				"Parent to child: root ===(k)===> b",
				"ambient \"c\" moves into ambient \"a\"",
				"ambient \"c\" moves into ambient \"b\""),
			steps("!recv(x).{ c[ in x.0 ] | x#send(k).0 } | send(a).send(b).0"
				+ " | a[ @recv(x).0 ] | b[ @recv(x).0 ]"));
	}

	/**
	 * Known behaviour of the original interpreter: the body of an abstraction sees only its own
	 * parameters, and not the names that are declared around the abstraction.
	 */
	@Test
	void nestedAbstractionSeesOnlyItsParameters() {
		assertEquals(
			List.of(CALL_F, CALL_G, "Local: root ===(x,b)===> root"),
			steps("proc f(x) { proc g(y) send(x,y).0 } | f(a).0 | g(b).0 | recv(u,v).0"));
	}

	@Test
	void copiedSearchUsesItsVariables() {
		assertEquals(
			List.of(CALL_F, "binding: x -> b", "Local: root ===(b,k)===> root"),
			steps("proc f(y) find x : a[ x[true] ] for send(x,y).0 | f(k).0 | recv(u,v).0 | a[ b[0] ]"));
	}

	@Test
	void searchAfterReplicatedReceiveUsesItsVariables() {
		assertEquals(
			List.of("Local: root ===(k)===> root", "binding: x -> b", "Local: root ===(b,k)===> root"),
			steps("!recv(y).find x : a[ x[true] ] for send(x,y).0 | send(k).recv(u,v).0 | a[ b[0] ]"));
	}

	@Test
	void replicatedSearchIsRepeatedAfterItsProcessContinues() {
		assertEquals(
			List.of(
				"binding: x -> b", "Local: root ===(b)===> root",
				"binding: x -> b", "Local: root ===(b)===> root",
				"binding: x -> b"),
			steps("!find x : a[ x[true] ] for send(x).0 | recv(u).recv(v).0 | a[ b[0] ]"));
	}

	@Test
	void guardOfCopiedReceiveDoesNotSeeItsParameter() {
		assertEquals(
			List.of("Local: root ===(a)===> root", "Local: root ===(b)===> root"),
			steps("!<x = x> recv(x).0 | send(a).send(b).0"));
	}
}
