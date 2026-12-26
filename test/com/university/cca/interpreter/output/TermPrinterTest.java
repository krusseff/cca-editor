package com.university.cca.interpreter.output;

import static com.university.cca.interpreter.InterpreterRunner.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.university.cca.interpreter.model.Program;

/**
 * Tests for the display of a program as ccaPL code.
 */
class TermPrinterTest {

	private static String print(String code) {
		Program program = parse(code);
		CcaOutput output = new CcaOutput();
		new TermPrinter(program, output).printProgram();
		return output.getOutput();
	}

	/** Without declarations and with one process, the code is between these line breaks. */
	private static String oneLine(String code) {
		return " \n \n" + code + " \n\n";
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"0",
		"send(a,b).recv(x).0",
		"@send(a).#send(a).::send(a).0",
		"n@send(a).n#send(a).n::send(a).0",
		"@recv(x).#recv(x).::recv(x).0",
		"n@recv(x).n#recv(x).n::recv(x).0",
		"f(a).@f(a).#f(a).::f(a).0",
		"n@f(a).n#f(a).n::f(a).0",
		"in n.out.del n.0",
		"new n send(n).0",
		"! recv(x).0",
		"send(a).{ 0 }",
		"send(a).b[ 0 ]",
		"find x,y : x=y for send(x).0",
		"< this > send(a).0",
		"< true | a[ false ] > send(a).0",
		"< (true) and (false) > send(a).0",
		"< (true) or (false) > send(a).0",
		"< d(a,b) > send(a).0"
	})
	void printsSingleProcessAsWritten(String code) {
		assertEquals(oneLine(code), print(code));
	}

	@ParameterizedTest
	@CsvSource(delimiter = ';', value = {
		"<not true> send(a).0;                '<  not (true) > send(a).0'",
		"<next true> send(a).0;               '<  next (true) > send(a).0'",
		"<somewhere true> send(a).0;          '<  somewhere (true) > send(a).0'",
		"send(a);                             send(a).0",
		"{ { 0 | send(a).0 } };               send(a).0",
		"send(a).proc f(x,y) 0;               'send(a).proc f(x,y)          0'"
	})
	void printsNormalisedProcess(String code, String expected) {
		assertEquals(oneLine(expected), print(code));
	}

	@Test
	void printsNestedAmbientsOnSeveralLines() {
		assertEquals(String.join("\n",
			" ",
			" ",
			"      a[ ",
			"            ::f(k).0",
			"         |  b#f(k).0",
			"         |  in q.out.del q.0",
			"      ]",
			"   | ",
			"      c[ ",
			"            d[ 0 ]",
			"         | ",
			"            proc g(x,y) send(y).0",
			"         |  @recv(x).{",
			"                     send(x).0",
			"                  |  recv().0",
			"               }",
			"      ] ",
			"",
			""),
			print("""
				a[ ::f(k).0 | b#f(k).0 | in q.out.del q.0 ]
				| c[ @recv(x).{ send(x).0 | recv().0 } | proc g(x,y) send(y).0 | d[ 0 ] ]"""));
	}

	@Test
	void printsDeclarations() {
		assertEquals(String.join("\n",
			" ",
			" BEGIN_DECLS",
			"",
			"   def d(x) = { somewhere (x[ this ])} ",
			"   def e() = {true} ",
			"",
			" END_DECLS",
			" ",
			"0 ",
			"",
			""),
			print("BEGIN_DECLS def d(x) = { somewhere (x[this]) } def e() = { true } END_DECLS 0"));
	}
}
