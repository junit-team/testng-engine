/*
 * Copyright 2021-2026 the original author or authors.
 *
 * All rights reserved. This program and the accompanying materials are
 * made available under the terms of the Eclipse Public License v2.0 which
 * accompanies this distribution and is available at
 *
 * https://www.eclipse.org/legal/epl-v20.html
 */

package org.junit.support.testng.engine;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.platform.commons.support.ReflectionSupport;
import org.testng.ITestNGListener;
import org.testng.TestNG;
import org.testng.TestNGException;

class TestNGConfig {

	// TestNG 7.13 added this setter. The engine still compiles against 7.5.1 for Java 8.
	private static final Method SET_COMMAND_LINE_METHODS = ReflectionSupport //
			.findMethod(TestNG.class, "setCommandLineMethods", List.class).orElse(null);

	String listener;
	List<String> commandLineMethods = new ArrayList<>();
	String groups;
	String excludedGroups;

	TestNG createTestNG() {
		TestNG testNG = SET_COMMAND_LINE_METHODS == null //
				? TestNGCliConfigurer_6_14.configure(this) //
				: configureWithSetters();

		// Since 7.13 a throwing data provider is skipped by default. Keep the 7.6+ behavior.
		// See https://github.com/testng-team/testng/pull/3588
		ReflectionSupport.findMethod(TestNG.class, "propagateDataProviderFailureAsTestFailure") //
				.ifPresent(method -> ReflectionSupport.invokeMethod(method, testNG));
		return testNG;
	}

	private TestNG configureWithSetters() {
		TestNG testNG = new TestNG();
		testNG.setGroups(groups);
		testNG.setExcludedGroups(excludedGroups);
		if (listener != null && !listener.isEmpty()) {
			testNG.setListenerClasses(loadListeners(listener));
		}
		if (!commandLineMethods.isEmpty()) {
			ReflectionSupport.invokeMethod(SET_COMMAND_LINE_METHODS, testNG, commandLineMethods);
		}
		return testNG;
	}

	private static List<Class<? extends ITestNGListener>> loadListeners(String listeners) {
		List<Class<? extends ITestNGListener>> classes = new ArrayList<>();
		// TestNG also accepts semicolons when there are no commas.
		for (String entry : listeners.split(listeners.contains(",") ? "," : ";", -1)) {
			String name = entry.trim();
			Class<?> type = ReflectionSupport.tryToLoadClass(name) //
					.getOrThrow(cause -> new TestNGException("Cannot load listener: " + name, cause));
			if (ITestNGListener.class.isAssignableFrom(type)) {
				classes.add(type.asSubclass(ITestNGListener.class));
			}
		}
		return classes;
	}
}
