package com.university.cca.interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.university.cca.interpreter.execution.ExecutionLimit;
import com.university.cca.interpreter.execution.ExecutionLimitException;
import com.university.cca.interpreter.execution.ReductionEngine;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.output.CcaOutput;
import com.university.cca.interpreter.output.TermPrinter;
import com.university.cca.interpreter.parser.CcaProgramParser;
import com.university.cca.interpreter.parser.ParseException;
import com.university.cca.interpreter.parser.TokenMgrError;

/**
 * Facade class for executing CCA programs using the integrated ccaPL interpreter.
 * Provides a clean API for the CCA Editor GUI to parse and execute .cca files.
 *
 * <p>Each execution has its own {@link Program} and its own {@link CcaOutput}.
 * Errors in a CCA program are reported with a {@link CcaException}.</p>
 *
 * <p>Based on ccaPL Interpreter version 2.0 by François Siewe (De Montfort University),
 * modified for verification of Tourist Guide System (2017).
 * Integrated into CCA Editor and developed further by Konstantin Rusev (2027) as version 2.1,
 * the Rusev Edition.</p>
 *
 * @author Konstantin Rusev
 * @version 1.0
 */
public final class CcaInterpreter {

	/** Version 2.0 is the original interpreter by François Siewe, which is in lib/ccaPL.jar. */
	public static final String VERSION = "2.1";

	private static final Logger LOG = LoggerFactory.getLogger(CcaInterpreter.class);

	/** An endless program can write more than the GUI can display. */
	private static final int MAX_OUTPUT_LENGTH_AFTER_LIMIT = 1_000_000;

	/** The output of the last execution, which is also needed when the execution fails. */
	private static CcaOutput lastOutput = new CcaOutput();

	private CcaInterpreter() {
		// Prevent instantiation — all methods are static
	}

	/**
	 * Executes a CCA program from a .cca file and returns the execution trace.
	 *
	 * @param ccaFilePath absolute or relative path to the .cca file
	 * @return the execution trace output as a string
	 * @throws CcaException if the CCA program contains errors or does not end within 30 seconds
	 * @throws IllegalArgumentException if the file path is null or empty
	 */
	public static String execute(String ccaFilePath) {
		return execute(ccaFilePath, ExecutionLimit.createDefault());
	}

	private static String execute(String ccaFilePath, ExecutionLimit limit) {
		if (ccaFilePath == null || ccaFilePath.trim().isEmpty()) {
			throw new IllegalArgumentException("CCA file path cannot be null or empty.");
		}

		LOG.info("Executing CCA program from file: {}", ccaFilePath);

		CcaOutput output = new CcaOutput();
		lastOutput = output;

		try {
			Program program = parse(ccaFilePath, output);
			output.println("CCA Parser Version " + VERSION + ":  CCA program parsed successfully.");

			if (program.isCodeDisplayed()) {
				new TermPrinter(program, output).printProgram();
			} else {
				output.println("\n");
			}

			new ReductionEngine(program, output, limit).run();

			LOG.info("CCA program execution completed successfully.");

			return output.getOutput();

		} catch (ParseException e) {
			output.println("CCA Parser Version " + VERSION + ":  Encountered errors during parse.");
			output.println(e.getMessage());
			LOG.error("CCA parse error: {}", e.getMessage());
			throw new CcaException("Parse error: " + e.getMessage(), e);

		} catch (TokenMgrError e) {
			output.println("CCA Parser Version " + VERSION + ":  Lexical error.");
			output.println(e.getMessage());
			LOG.error("CCA lexical error: {}", e.getMessage());
			throw new CcaException("Lexical error: " + e.getMessage(), e);

		} catch (CcaException e) {
			LOG.error("CCA execution error: {}", e.getMessage());
			throw e;

		} catch (Exception e) {
			LOG.error("Unexpected error during CCA execution: {}", e.getMessage(), e);
			throw new CcaException("Unexpected error: " + e.getMessage(), e);
		}
	}

	/**
	 * Executes a CCA program and returns both success status and output.
	 * Unlike {@link #execute(String)}, this method does not throw exceptions
	 * for CCA program errors — it wraps them in the result.
	 *
	 * @param ccaFilePath absolute or relative path to the .cca file
	 * @return an {@link ExecutionResult} with success status and output
	 */
	public static ExecutionResult executeWithResult(String ccaFilePath) {
		return executeWithResult(ccaFilePath, ExecutionLimit.createDefault());
	}

	static ExecutionResult executeWithResult(String ccaFilePath, ExecutionLimit limit) {
		try {
			String output = execute(ccaFilePath, limit);
			return new ExecutionResult(true, output, null);
		} catch (ExecutionLimitException e) {
			String partialOutput = lastOutput.getBeginning(MAX_OUTPUT_LENGTH_AFTER_LIMIT);
			return new ExecutionResult(false, partialOutput, e.getMessage());
		} catch (CcaException e) {
			String partialOutput = lastOutput.getOutput();
			return new ExecutionResult(false, partialOutput, e.getMessage());
		} catch (Exception e) {
			String partialOutput = lastOutput.getOutput();
			return new ExecutionResult(false, partialOutput, "Unexpected error: " + e.getMessage());
		}
	}

	/**
	 * Writes the banner and parses the file.
	 */
	private static Program parse(String ccaFilePath, CcaOutput output) throws IOException, ParseException {
		try (InputStream source = new FileInputStream(ccaFilePath)) {
			output.println(
				"     ******************************************\n" +
				"     **                                      **\n" +
				"     **                                      **\n" +
				"     **    CCA Interpreter version " + VERSION + "       **\n" +
				"     **    Rusev Edition                     **\n" +
				"     **                                      **\n" +
				"     **    Konstantin Rusev (2027)           **\n" +
				"     **    Based on ccaPL 2.0 by F. Siewe    **\n" +
				"     **                                      **\n" +
				"     ******************************************\n"
			);
			output.println("CCA Parser Version " + VERSION + ":  Reading from file " + ccaFilePath + " . . .");
			return CcaProgramParser.parse(source, output);
		}
	}

	/**
	 * Holds the result of a CCA program execution.
	 */
	public static class ExecutionResult {

		private final boolean success;
		private final String output;
		private final String errorMessage;

		public ExecutionResult(boolean success, String output, String errorMessage) {
			this.success = success;
			this.output = output != null ? output : "";
			this.errorMessage = errorMessage;
		}

		public boolean isSuccess() {
			return success;
		}

		public String getOutput() {
			return output;
		}

		public String getErrorMessage() {
			return errorMessage;
		}

		public boolean hasOutput() {
			return output != null && !output.isEmpty();
		}
	}
}
