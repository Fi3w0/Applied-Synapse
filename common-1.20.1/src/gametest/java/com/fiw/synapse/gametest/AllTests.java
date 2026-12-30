package com.fiw.synapse.gametest;

/** Every group of tests. Each loader calls this once, when it asks for tests. */
public final class AllTests {
	public static void register() {
		AddonTestRegistration.tests();
		AnchorGameTestRegistration.tests();
		AutomationTestRegistration.tests();
		BreakTestRegistration.tests();
		CensusGameTestRegistration.tests();
		CompletenessRegistration.tests();
		FarmingTestRegistration.tests();
		GameTestRegistration.tests();
		HardeningDocGapsRegistration.tests();
		HardeningItemLossRegistration.tests();
		HardeningPerfRegistration.tests();
		HardeningPermissionsRegistration.tests();
		HardeningRound20Registration.tests();
		HardeningRound22Registration.tests();
		HardeningRound24Registration.tests();
		HardeningRound28Registration.tests();
		HardeningRound30Registration.tests();
		HardeningRound32Registration.tests();
		HardeningRound33Registration.tests();
		HardeningRound34Registration.tests();
		HardeningRound35Registration.tests();
		HardeningRound36Registration.tests();
		HardeningRound37Registration.tests();
		HardeningRound38Registration.tests();
		HardeningRound41Registration.tests();
		HardeningRound42Registration.tests();
		HardeningRound43Registration.tests();
		HardeningRound44Registration.tests();
		HardeningRound45Registration.tests();
		HardeningRound46Registration.tests();
		HardeningRound48Registration.tests();
		HardeningRound49Registration.tests();
		HardeningRound50Registration.tests();
		HardeningRound51Registration.tests();
		HardeningRound52Registration.tests();
		HardeningRound53Registration.tests();
		HardeningRound54Registration.tests();
		HardeningRound57Registration.tests();
		HardeningRound58Registration.tests();
		HardeningRound59Registration.tests();
		HardeningRound60Registration.tests();
		HardeningRound61Registration.tests();
		HardeningRound62Registration.tests();
		HardeningRound64Registration.tests();
		LongRunRegistration.tests();
		MenuGuardTestRegistration.tests();
		OddInputTestRegistration.tests();
		ParityTestRegistration.tests();
		PerfReport.tests();
		ReloadTestRegistration.tests();
		RingTestRegistration.tests();
		SecurityTestRegistration.tests();
		SharedCodeRegistration.tests();
		SteadyCostRegistration.tests();
		SynapseWrenchTestRegistration.tests();
	}

	private AllTests() {
	}
}
