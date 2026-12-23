package com.university.cca.interpreter.model;

import java.util.List;

/**
 * A named context expression: <code>def name(parameters) = { expression }</code>.
 */
public record Definition(String name, List<String> parameters, ContextExpression expression) {
}
