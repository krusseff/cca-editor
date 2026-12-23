package com.university.cca.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Utility class for executing CCA scenarios using the ccaPL interpreter JAR.
 * 
 * The ccaPL interpreter (version 2.0) was created by François Siewe at De Montfort University.
 * It parses and executes CCA (Calculus of Context-aware Ambients) programs.
 * 
 * Usage: java -jar ccaPL.jar NameOfFile.cca
 * 
 * @author Konstantin Rusev
 * @version 1.0
 */
public final class CcaPlExecutor {

	private static final Logger logger = LoggerFactory.getLogger(CcaPlExecutor.class);

	private static final String CCAPL_JAR_PATH = "./lib/ccaPL.jar";
	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	/** The jar writes this line only if the program has no syntax errors. */
	private static final String PARSED_SUCCESSFULLY = "CCA program parsed successfully.";

	/** An endless program can write about 100 MB until the timeout, which is too much to display. */
	private static final int MAX_OUTPUT_LENGTH_AFTER_TIMEOUT = 1_000_000;

	private CcaPlExecutor() {
		// Prevent creating an object of type CcaPlExecutor class
	}

	/**
	 * Executes a CCA scenario file using the ccaPL interpreter JAR.
	 * Runs the command: java -jar ccaPL.jar [ccaFilePath]
	 * The execution is stopped if it takes longer than 30 seconds.
	 * 
	 * @param ccaFilePath the path to the .cca file to execute
	 * @return an ExecutionResult containing the output and status
	 */
	public static ExecutionResult execute(String ccaFilePath) {
		return execute(ccaFilePath, TIMEOUT);
	}

	static ExecutionResult execute(String ccaFilePath, Duration timeout) {
		logger.info("Starting CCA scenario execution for file: {}", ccaFilePath);

		if (ccaFilePath == null || ccaFilePath.trim().isEmpty()) {
			String error = "CCA file path is null or empty. Please provide a valid .cca file path.";
			logger.error(error);
			return new ExecutionResult(false, "", error);
		}

		File jarFile = new File(CCAPL_JAR_PATH);
		if (!jarFile.exists()) {
			String error = "ccaPL interpreter JAR not found at: " + jarFile.getAbsolutePath();
			logger.error(error);
			return new ExecutionResult(false, "", error);
		}

		File ccaFile = new File(ccaFilePath);
		if (!ccaFile.exists()) {
			String error = "CCA file not found at: " + ccaFile.getAbsolutePath()
					+ "\nPlease generate the CCA file first using the CCA Generator.";
			logger.error("CCA file not found at: {}", ccaFile.getAbsolutePath());
			return new ExecutionResult(false, "", error);
		}

		Path outputFile = null;
		try {
			outputFile = Files.createTempFile("ccapl-output", ".txt");
			return runJar(jarFile, ccaFile, outputFile, timeout);

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			logger.error("CCA execution was interrupted for file: {}", ccaFilePath, e);
			return new ExecutionResult(false, "", "CCA scenario execution was interrupted.");

		} catch (Exception e) {
			String error = "Failed to execute CCA scenario: " + e.getMessage()
					+ "\nPlease ensure Java is installed and available in the system PATH.";
			logger.error("Exception during CCA execution for file: {}", ccaFilePath, e);
			return new ExecutionResult(false, "", error);

		} finally {
			deleteOutputFile(outputFile);
		}
	}

	/**
	 * Runs the interpreter. It writes to a file and not to a pipe, so that waiting for
	 * the end of the process does not depend on reading its output.
	 */
	private static ExecutionResult runJar(File jarFile, File ccaFile, Path outputFile, Duration timeout)
			throws IOException, InterruptedException {
		ProcessBuilder processBuilder = new ProcessBuilder(
			"java", "-jar", jarFile.getAbsolutePath(), ccaFile.getAbsolutePath()
		);
		processBuilder.redirectErrorStream(true);
		processBuilder.redirectOutput(outputFile.toFile());

		logger.info("Executing command: java -jar {} {}", jarFile.getAbsolutePath(), ccaFile.getAbsolutePath());

		Process process = processBuilder.start();
		boolean finished;
		try {
			finished = process.waitFor(timeout);
		} finally {
			process.destroyForcibly();
		}

		if (!finished) {
			process.waitFor();
			String error = "CCA scenario execution timed out after " + timeout.toSeconds() + " seconds.\n"
					+ "The scenario may contain infinite loops or too many reduction steps.\n"
					+ "If the output is long, only its beginning is shown.";
			logger.error("CCA execution timed out for file: {}", ccaFile);
			return new ExecutionResult(false, readOutput(outputFile, MAX_OUTPUT_LENGTH_AFTER_TIMEOUT), error);
		}

		int exitCode = process.exitValue();
		String output = readOutput(outputFile, Integer.MAX_VALUE);

		if (exitCode != 0) {
			logger.error("CCA execution failed with exit code: {} for file: {}", exitCode, ccaFile);
			return new ExecutionResult(false, output, "CCA interpreter exited with code: " + exitCode);
		}
		if (!output.contains(PARSED_SUCCESSFULLY)) {
			logger.error("CCA program has syntax errors, file: {}", ccaFile);
			return new ExecutionResult(false, output,
				"The CCA program has syntax errors. See the output for the position of the first error.");
		}
		logger.info("CCA scenario executed successfully. Output length: {} characters", output.length());
		return new ExecutionResult(true, output, "");
	}

	/**
	 * Reads whole lines until the end of the file or until the text reaches the maximum length.
	 */
	private static String readOutput(Path outputFile, int maxLength) throws IOException {
		StringBuilder output = new StringBuilder();
		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(new FileInputStream(outputFile.toFile()), StandardCharsets.UTF_8))) {
			String line;
			while (output.length() < maxLength && (line = reader.readLine()) != null) {
				output.append(line).append("\n");
			}
		}
		return output.toString();
	}

	private static void deleteOutputFile(Path outputFile) {
		if (outputFile == null) {
			return;
		}
		try {
			Files.deleteIfExists(outputFile);
		} catch (IOException e) {
			logger.warn("The temporary output file could not be deleted: {}", outputFile, e);
		}
	}

	/**
	 * Checks whether the ccaPL interpreter JAR file exists at the expected location.
	 * 
	 * @return true if the JAR file exists, false otherwise
	 */
	public static boolean isJarAvailable() {
		return new File(CCAPL_JAR_PATH).exists();
	}

	/**
	 * Holds the result of a CCA scenario execution.
	 */
	public static class ExecutionResult {
		private final boolean success;
		private final String output;
		private final String errorMessage;

		public ExecutionResult(boolean success, String output, String errorMessage) {
			this.success = success;
			this.output = output;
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
			return output != null && !output.trim().isEmpty();
		}
	}
}
