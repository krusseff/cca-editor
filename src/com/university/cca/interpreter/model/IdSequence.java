package com.university.cca.interpreter.model;

/**
 * Gives a unique identifier to each new binding of a program.
 */
public class IdSequence {

	private int next;

	public int next() {
		return next++;
	}
}
