package com.university.cca.interpreter.parser;

import static com.university.cca.interpreter.InterpreterRunner.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.university.cca.interpreter.CcaException;
import com.university.cca.interpreter.model.Abstraction;
import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Binding;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.ContextExpression;
import com.university.cca.interpreter.model.Direction;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.model.Term;
import com.university.cca.interpreter.output.CcaOutput;

/**
 * Tests that the parser builds the right model and reports the mistakes in a program.
 */
class CcaProgramParserTest {

	private static Body bodyOf(String code) {
		return parse(code).getRoot().getBody();
	}

	private static Capability firstCapability(String code) {
		return (Capability) bodyOf(code).getProcesses().get(0).get(0);
	}

	private static InputStream stream(String code) {
		return new ByteArrayInputStream(code.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void separatesParallelComponents() {
		Body body = bodyOf("a[ b[ 0 ] ] | proc f(x,y) 0 | send(m).recv(x).0 | 0");

		assertEquals(1, body.getChildren().size());
		assertEquals(1, body.getAbstractions().size());
		assertEquals(1, body.getProcesses().size());
		assertEquals(2, body.getProcesses().get(0).size());

		Ambient a = body.getChildren().get(0);
		assertEquals("a", a.getName());
		assertEquals("b", a.getBody().getChildren().get(0).getName());
		assertSame(a, a.getBody().getChildren().get(0).getParent());

		Abstraction f = body.getAbstractions().get(0);
		assertEquals("f", f.name());
		assertEquals(List.of("x", "y"), f.parameters());
		assertTrue(f.body().isEmpty());
	}

	@ParameterizedTest
	@CsvSource(delimiter = ';', nullValues = "-", value = {
		"send(m).0;     SEND;    LOCAL;   -",
		"@send(m).0;    SEND;    PARENT;  -",
		"#send(m).0;    SEND;    CHILD;   -",
		"::send(m).0;   SEND;    SIBLING; -",
		"n@send(m).0;   SEND;    PARENT;  n",
		"n#send(m).0;   SEND;    CHILD;   n",
		"n::send(m).0;  SEND;    SIBLING; n",
		"recv(m).0;     RECEIVE; LOCAL;   -",
		"@recv(m).0;    RECEIVE; PARENT;  -",
		"#recv(m).0;    RECEIVE; CHILD;   -",
		"::recv(m).0;   RECEIVE; SIBLING; -",
		"n@recv(m).0;   RECEIVE; PARENT;  n",
		"n#recv(m).0;   RECEIVE; CHILD;   n",
		"n::recv(m).0;  RECEIVE; SIBLING; n",
		"f(m).0;        CALL;    LOCAL;   -",
		"@f(m).0;       CALL;    PARENT;  -",
		"#f(m).0;       CALL;    CHILD;   -",
		"::f(m).0;      CALL;    SIBLING; -",
		"n@f(m).0;      CALL;    PARENT;  n",
		"n#f(m).0;      CALL;    CHILD;   n",
		"n::f(m).0;     CALL;    SIBLING; n"
	})
	void readsCommunicationAndCalls(String code, CapabilityKind kind, Direction direction, String location) {
		Capability capability = firstCapability(code);

		assertEquals(kind, capability.getKind());
		assertEquals(direction, capability.getDirection());
		assertEquals(location, capability.getLocation());
		assertEquals(kind == CapabilityKind.CALL ? "f" : null, capability.getName());
		assertEquals(List.of("m"), capability.getParameters());
	}

	@ParameterizedTest
	@CsvSource(delimiter = ';', nullValues = "-", value = {
		"in n.0;               ENTER;       n",
		"out.0;                EXIT;        -",
		"del n.0;              DELETE;      n",
		"new n 0;              RESTRICTION; n",
		"!recv(x).0;           REPLICATION; -",
		"{ send(x).0 | 0 };    BLOCK;       -",
		"find x : true for 0;  SEARCH;      -"
	})
	void readsOtherCapabilities(String code, CapabilityKind kind, String name) {
		Capability capability = firstCapability(code);

		assertEquals(kind, capability.getKind());
		assertEquals(name, capability.getName());
		assertEquals(kind.hasOwnProcess(), capability.getProcess() != null);
	}

	@Test
	void declaresParametersForContinuation() {
		List<Term> process = bodyOf("recv(x).send(x).0").getProcesses().get(0);

		assertTrue(process.get(0).getEnvironment().contains("x"));
		assertSame(process.get(0).getEnvironment(), process.get(1).getEnvironment());
	}

	@Test
	void ambientNameBecomesFreeName() {
		Program program = parse("a[ b[ 0 ] | a[ 0 ] ] | new n n[ 0 ]");

		assertEquals(2, program.getRoot().getEnvironment().size());
		assertEquals(Binding.FREE_NAME_ID, program.getRoot().getEnvironment().idOf("a"));
		assertTrue(program.getRoot().getEnvironment().contains("b"));
		assertFalse(program.getRoot().getEnvironment().contains("n"));
	}

	@Test
	void readsDeclarations() {
		Program program = parse("""
			BEGIN_DECLS
				display code
				display congruence
				def d(x,y) = { x = y }
			END_DECLS
			0""");

		assertTrue(program.hasDeclarations());
		assertTrue(program.isCodeDisplayed());
		assertTrue(program.isCongruenceDisplayed());
		assertEquals("d", program.getDefinitions().get(0).name());
		assertEquals(List.of("x", "y"), program.getDefinitions().get(0).parameters());
		assertNotNull(program.getDefinitions().get(0).expression());
	}

	@Test
	void declarationsOfPreviousProgramAreForgotten() {
		parse("BEGIN_DECLS display code def d() = { true } END_DECLS new n 0");

		Program program = parse("new n 0");

		assertFalse(program.hasDeclarations());
		assertFalse(program.isCodeDisplayed());
		assertEquals(List.of(), program.getDefinitions());
		assertEquals(1, program.getIds().next());
	}

	@Test
	void ignoresComments() {
		assertEquals(1, bodyOf("// first\nsend(a).0 /* second\n line */").getProcesses().size());
	}

	@Test
	void readsGuard() {
		ContextExpression guard = firstCapability("<a[true] | b[true] and not c = d> send(m).0").getCondition();

		ContextExpression.And and = assertInstanceOf(ContextExpression.And.class, guard);
		ContextExpression.Parallel parallel = assertInstanceOf(ContextExpression.Parallel.class, and.left());
		assertEquals(2, parallel.components().size());
		assertInstanceOf(ContextExpression.Located.class, parallel.components().get(0));
		assertInstanceOf(ContextExpression.Not.class, and.right());
		assertNull(firstCapability("send(m).0").getCondition());
	}

	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
		"<true> { send(a).0 };             a guard cannot be followed by a \"{\".",
		"<true> <true> send(a).0;          cascading guards not allowed.",
		"<true> 0;                         a guard must be followed by a capability.",
		"<true> a[ 0 ];                    a guard must be followed by a capability.",
		"<d() | true> send(a).0;           Definition \"d\" cannot be composed in parallel.",
		"<true | d()> send(a).0;           Definition \"d\" cannot be composed in parallel."
	})
	void reportsMistake(String code, String description) {
		CcaOutput output = new CcaOutput();

		CcaException exception = assertThrows(CcaException.class, () -> CcaProgramParser.parse(stream(code), output));

		assertEquals("CCA interpreter error", exception.getMessage());
		assertEquals("\nERROR: " + description + "\n", output.getOutput());
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"",
		"a[ send(x).0",
		"a[ 0 ] b[ 0 ]",
		"a[ 0 ].0",
		"send m",
		"a::0",
		"a@0",
		"a#0",
		"a 0",
		"@0",
		"#0",
		"::0",
		"<a> send(x).0",
		"<and> send(x).0",
		"<not and> send(x).0",
		"<next and> send(x).0",
		"BEGIN_DECLS display 0 END_DECLS 0",
		"BEGIN_DECLS def d() = true END_DECLS 0"
	})
	void reportsSyntaxError(String code) {
		assertThrows(ParseException.class, () -> CcaProgramParser.parse(stream(code), new CcaOutput()));
	}

	@Test
	void syntaxErrorHasPosition() {
		ParseException exception = assertThrows(ParseException.class,
			() -> CcaProgramParser.parse(stream("a[ send(x).0"), new CcaOutput()));

		assertTrue(exception.getMessage().startsWith("Encountered \"<EOF>\" at line 1, column 12."));
	}

	@Test
	void unknownCharacterIsLexicalError() {
		TokenMgrError error = assertThrows(TokenMgrError.class,
			() -> CcaProgramParser.parse(stream("a[ % ]"), new CcaOutput()));

		assertEquals("Lexical error at line 1, column 4.  Encountered: \"%\" (37), after : \"\"", error.getMessage());
	}

	@Test
	void parserWorksAfterError() {
		assertThrows(ParseException.class, () -> CcaProgramParser.parse(stream("a[ | ]"), new CcaOutput()));
		assertThrows(TokenMgrError.class, () -> CcaProgramParser.parse(stream("%"), new CcaOutput()));

		assertEquals(1, bodyOf("a[ 0 ]").getChildren().size());
	}
}
