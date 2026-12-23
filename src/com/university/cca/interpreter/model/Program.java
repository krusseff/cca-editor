package com.university.cca.interpreter.model;

import java.util.List;

/**
 * A parsed ccaPL program: the root ambient, the declarations and the display options.
 */
public class Program {

	private static final String ROOT_NAME = "root";

	private final IdSequence ids = new IdSequence();
	private final Ambient root = new Ambient(ROOT_NAME, new Environment(), null);

	private List<Definition> definitions = List.of();
	private boolean declared;
	private boolean codeDisplayed;
	private boolean congruenceDisplayed;

	/**
	 * Returns the ambient that contains the whole program.
	 */
	public Ambient getRoot() {
		return root;
	}

	/**
	 * Returns the source of the identifiers for the names of this program.
	 */
	public IdSequence getIds() {
		return ids;
	}

	public List<Definition> getDefinitions() {
		return definitions;
	}

	/**
	 * Sets the definitions of the <code>BEGIN_DECLS ... END_DECLS</code> section.
	 */
	public void setDefinitions(List<Definition> definitions) {
		this.definitions = definitions;
		this.declared = true;
	}

	/**
	 * Tells whether the program has a <code>BEGIN_DECLS ... END_DECLS</code> section, which may be empty.
	 */
	public boolean hasDeclarations() {
		return declared;
	}

	/**
	 * Tells whether the code is displayed after each step (<code>display code</code>).
	 */
	public boolean isCodeDisplayed() {
		return codeDisplayed;
	}

	public void displayCode() {
		this.codeDisplayed = true;
	}

	/**
	 * Tells whether renaming and replication are displayed (<code>display congruence</code>).
	 */
	public boolean isCongruenceDisplayed() {
		return congruenceDisplayed;
	}

	public void displayCongruence() {
		this.congruenceDisplayed = true;
	}
}
