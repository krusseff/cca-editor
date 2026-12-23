package com.university.cca.interpreter.parser;

import java.io.InputStream;

import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.output.CcaOutput;

/**
 * Parses ccaPL programs. Hides that the generated parser keeps its state in static fields.
 */
public final class CcaProgramParser {

	private static boolean parserCreated;

	private CcaProgramParser() {
		// Prevent creating an object of type CcaProgramParser class
	}

	/**
	 * Parses a ccaPL program.
	 *
	 * @param source the text of the program
	 * @param output receives the description of a mistake that is reported with a
	 *               {@link com.university.cca.interpreter.CcaException}
	 * @return the model of the program
	 * @throws ParseException if the text does not follow the grammar
	 * @throws TokenMgrError if the text contains a character that ccaPL does not allow
	 */
	public static Program parse(InputStream source, CcaOutput output) throws ParseException {
		if (parserCreated) {
			Cca_parser.ReInit(source);
		} else {
			new Cca_parser(source);
			parserCreated = true;
		}
		return Cca_parser.program(new ModelBuilder(output));
	}
}
