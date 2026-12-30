package com.fiw.synapse.gametest;

import java.util.List;

import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

/** Hands every test to Fabric's test server. */
public final class TestStart {
	@GameTestGenerator
	public List<TestFunction> tests() {
		AllTests.register();
		return TestSuite.generate();
	}
}
