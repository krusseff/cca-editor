package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for <code>send</code> and <code>recv</code> in each direction.
 */
class CommunicationRuleTest {

	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
		"send(m).0 | recv(x).0;                 Local: root ===(m)===> root",
		"recv(x).0 | send(m).0;                 Local: root ===(m)===> root",
		"a[ #send(m).0 | b[ @recv(x).0 ] ];     Parent to child: a ===(m)===> b",
		"a[ b#send(m).0 | b[ a@recv(x).0 ] ];   Parent to child: a ===(m)===> b",
		"a[ #recv(x).0 | b[ @send(m).0 ] ];     Child to parent: b ===(m)===> a",
		"a[ b#recv(x).0 | b[ a@send(m).0 ] ];   Child to parent: b ===(m)===> a",
		"a[ ::send(m).0 ] | b[ ::recv(x).0 ];   Sibling to sibling: a ===(m)===> b",
		"a[ b::send(m).0 ] | b[ a::recv(x).0 ]; Sibling to sibling: a ===(m)===> b",
		"a[ ::recv(x).0 ] | b[ ::send(m).0 ];   Sibling to sibling: b ===(m)===> a",
		"a[ b::recv(x).0 ] | b[ a::send(m).0 ]; Sibling to sibling: b ===(m)===> a"
	})
	void passesMessage(String code, String step) {
		assertEquals(List.of(step), steps(code));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"a[ ::send(m).0 ] | b[ ::recv(x,y).0 ]",
		"a[ ::send(m).0 ] | b[ ::send(m).0 ]",
		"a[ ::send(m).0 ] | b[ @recv(x).0 ]",
		"a[ c::send(m).0 ] | b[ ::recv(x).0 ]",
		"a[ ::send(m).0 ] | b[ c::recv(x).0 ]",
		"a[ ::send(m).0 ] | b[ <false> ::recv(x).0 ]",
		"a[ <false> ::send(m).0 ] | b[ ::recv(x).0 ]",
		"a[ c#send(m).0 | b[ @recv(x).0 ] ]",
		"a[ #send(m).0 | b[ c@recv(x).0 ] ]",
		"@send(m).0 | ::recv(x).0",
		"send(m).0"
	})
	void waitsForFittingPartner(String code) {
		assertEquals(List.of(), steps(code));
	}

	@Test
	void replacesParametersWithReceivedValues() {
		assertEquals(
			List.of("Local: root ===(a,b)===> root", "Local: root ===(b)===> root"),
			steps("send(a,b).0 | recv(x,y).send(y).0 | recv(z).0"));
	}

	@Test
	void forwardsReceivedMessage() {
		assertEquals(
			List.of("Sibling to sibling: a ===(m)===> b", "Sibling to sibling: b ===(m)===> c"),
			steps("a[ ::send(m).0 ] | b[ a::recv(x).::send(x).0 ] | c[ ::recv(y).0 ]"));
	}

	@Test
	void sendsEmptyMessage() {
		assertEquals(List.of("Local: root ===()===> root"), steps("send().0 | recv().0"));
	}

	@Test
	void skipsPartnerWithOtherName() {
		assertEquals(
			List.of("Sibling to sibling: a ===(m)===> c"),
			steps("a[ c::send(m).0 ] | b[ ::recv(x).0 ] | c[ ::recv(x).0 ]"));
	}

	@Test
	void skipsPartnerWhoseGuardDoesNotHold() {
		assertEquals(
			List.of("Sibling to sibling: a ===(m)===> c"),
			steps("a[ ::send(m).0 ] | b[ <false> ::recv(x).0 ] | c[ ::recv(x).0 ]"));
	}

	@Test
	void receivedNameCanBeUsedAsLocation() {
		assertEquals(
			List.of("Sibling to sibling: a ===(c)===> b", "Sibling to sibling: b ===(k)===> c"),
			steps("a[ ::send(c).0 ] | b[ ::recv(x).x::send(k).0 ] | c[ ::recv(y).0 ]"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"b[ #send(m).0 | a[ @recv(x).c[ 0 ] | @recv(x).0 ] | #send(m).0 ]",
		"b[ #send(m).0 | a[ @recv(x).proc f() 0 | @recv(x).0 ] | #send(m).0 ]"
	})
	void skipsProcessThatContinuesWithAmbientOrAbstraction(String code) {
		String step = "Parent to child: b ===(m)===> a";
		assertEquals(List.of(step, step), steps(code));
	}

	@Test
	void ambientAfterCapabilityIsExecuted() {
		assertEquals(
			List.of(
				"Parent to child: b ===(m)===> a",
				"Parent to child: b ===(m)===> a",
				"Child to parent: c ===(k)===> a"),
			steps("b[ #send(m).0 | a[ @recv(x).c[ @send(k).0 ] | @recv(x).#recv(y).0 ] | #send(m).0 ]"));
	}
}
