package com.university.cca.interpreter.output;

/**
 * Collects the output of one execution of the ccaPL interpreter,
 * so that it can be displayed in the CCA Editor GUI.
 *
 * @author Konstantin Rusev
 * @version 2.0
 */
public class CcaOutput {

	private final StringBuilder buffer = new StringBuilder();

	public void print(String s) {
		buffer.append(s);
	}

	public void println(String s) {
		buffer.append(s).append("\n");
	}

	public int length() {
		return buffer.length();
	}

	public String getOutput() {
		return buffer.toString();
	}

	/**
	 * Returns the output, or only its beginning if it is longer than the given length.
	 */
	public String getBeginning(int maxLength) {
		return buffer.substring(0, Math.min(maxLength, buffer.length()));
	}
}
