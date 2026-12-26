package com.university.cca.interpreter.model;

import java.util.List;

/**
 * A capability: one step of a sequential process, with an optional guard.
 *
 * <p>Which properties are set depends on the kind. For example, a location is set only
 * for communication and calls that name their partner, as in <code>n::send(x)</code>.</p>
 */
public final class Capability implements Term {

	private final CapabilityKind kind;
	private final Direction direction;
	private final String location;
	private final String name;
	private final List<String> parameters;
	private final Environment environment;
	private ContextExpression condition;
	private ReplicationLock lock;
	private Body process;

	private Capability(CapabilityKind kind, Direction direction, String location, String name,
					   List<String> parameters, Environment environment) {
		this.kind = kind;
		this.direction = direction;
		this.location = location;
		this.name = name;
		this.parameters = parameters;
		this.environment = environment;
	}

	/**
	 * Creates a <code>send</code> or a <code>recv</code>.
	 *
	 * @param location the name of the partner, or <code>null</code> if any partner is accepted
	 */
	public static Capability communication(CapabilityKind kind, Direction direction, String location,
										   List<String> parameters, Environment environment) {
		return new Capability(kind, direction, location, null, parameters, environment);
	}

	/**
	 * Creates a call to a process abstraction.
	 *
	 * @param location the name of the ambient that owns the abstraction, or <code>null</code> for any ambient
	 */
	public static Capability call(Direction direction, String location, String name,
								  List<String> arguments, Environment environment) {
		return new Capability(CapabilityKind.CALL, direction, location, name, arguments, environment);
	}

	/**
	 * Creates <code>in name</code>, <code>del name</code> or <code>out</code>, which has no name.
	 */
	public static Capability mobility(CapabilityKind kind, String name, Environment environment) {
		return new Capability(kind, Direction.LOCAL, null, name, null, environment);
	}

	/**
	 * Creates <code>new name</code>.
	 */
	public static Capability restriction(String name, Environment environment) {
		return new Capability(CapabilityKind.RESTRICTION, Direction.LOCAL, null, name, null, environment);
	}

	/**
	 * Creates <code>find variables : condition for ...</code>.
	 */
	public static Capability search(List<String> variables, ContextExpression condition, Environment environment) {
		Capability search = new Capability(
			CapabilityKind.SEARCH, Direction.LOCAL, null, null, variables, environment);
		search.condition = condition;
		return search;
	}

	/**
	 * Creates a replication that can be copied immediately.
	 */
	public static Capability replication(Environment environment) {
		Capability replication = new Capability(
			CapabilityKind.REPLICATION, Direction.LOCAL, null, null, null, environment);
		replication.lock = new ReplicationLock(false);
		return replication;
	}

	/**
	 * Creates a block of parallel processes.
	 */
	public static Capability block(Body process, Environment environment) {
		Capability block = new Capability(CapabilityKind.BLOCK, Direction.LOCAL, null, null, null, environment);
		block.process = process;
		return block;
	}

	/**
	 * Returns a capability with the same properties in another environment.
	 * The lock is shared, and the contained process is not copied.
	 */
	public Capability withEnvironment(Environment newEnvironment) {
		Capability copy = new Capability(kind, direction, location, name, parameters, newEnvironment);
		copy.condition = condition;
		copy.lock = lock;
		return copy;
	}

	/**
	 * Lets the replication wait for the execution of a capability of its last copy.
	 */
	public void applyLock(ReplicationLock newLock) {
		if (kind == CapabilityKind.REPLICATION || kind == CapabilityKind.BLOCK) {
			process.applyLock(newLock);
		} else {
			lock = newLock;
		}
	}

	/**
	 * Allows the replication that produced this capability to make another copy.
	 */
	public void openLock() {
		if (lock != null) {
			lock.open();
		}
	}

	public CapabilityKind getKind() {
		return kind;
	}

	public Direction getDirection() {
		return direction;
	}

	public String getLocation() {
		return location;
	}

	public boolean hasLocation() {
		return location != null;
	}

	public String getName() {
		return name;
	}

	/**
	 * Returns the value of the capability's name in its environment.
	 */
	public String getCurrentName() {
		return environment.valueOf(name);
	}

	public List<String> getParameters() {
		return parameters;
	}

	@Override
	public Environment getEnvironment() {
		return environment;
	}

	/**
	 * Returns the guard or the condition of a search, or <code>null</code> if there is none.
	 */
	public ContextExpression getCondition() {
		return condition;
	}

	public void setCondition(ContextExpression condition) {
		this.condition = condition;
	}

	public ReplicationLock getLock() {
		return lock;
	}

	public void setLock(ReplicationLock lock) {
		this.lock = lock;
	}

	/**
	 * Returns the contained process, or <code>null</code> if this kind of capability has none.
	 */
	public Body getProcess() {
		return process;
	}

	public void setProcess(Body process) {
		this.process = process;
	}
}
