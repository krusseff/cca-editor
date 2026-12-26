package com.university.cca.interpreter.model;

/**
 * The kinds of capabilities in ccaPL.
 */
public enum CapabilityKind {

	/** <code>new n P</code> */
	RESTRICTION,

	/** <code>find x,y : E for P</code> */
	SEARCH,

	/** <code>!P</code> */
	REPLICATION,

	/** <code>{ P | Q }</code> */
	BLOCK,

	/** A call to a process abstraction, for example <code>n::f(x)</code>. */
	CALL,

	/** <code>recv(x)</code>, with an optional direction and location. */
	RECEIVE,

	/** <code>send(x)</code>, with an optional direction and location. */
	SEND,

	/** <code>del n</code> */
	DELETE,

	/** <code>in n</code> */
	ENTER,

	/** <code>out</code> */
	EXIT;

	/**
	 * Tells whether a capability of this kind contains the process that follows it.
	 */
	public boolean hasOwnProcess() {
		return switch (this) {
			case RESTRICTION, SEARCH, REPLICATION, BLOCK -> true;
			case CALL, RECEIVE, SEND, DELETE, ENTER, EXIT -> false;
		};
	}
}
