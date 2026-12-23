package com.university.cca.interpreter.model;

/**
 * Controls when a replicated process may be copied again.
 * The lock closes when a copy is made, and opens when a capability of that copy is executed.
 */
public class ReplicationLock {

	private boolean closed;

	public ReplicationLock(boolean closed) {
		this.closed = closed;
	}

	public boolean isClosed() {
		return closed;
	}

	public void open() {
		closed = false;
	}
}
