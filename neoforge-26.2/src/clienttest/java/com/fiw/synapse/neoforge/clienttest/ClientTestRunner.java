package com.fiw.synapse.neoforge.clienttest;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/**
 * Runs the wanted scenarios, writes the verdict to {@code clienttest-result.txt} in the game
 * directory and quits. {@code scripts/clienttest} turns that file into an exit code: no file
 * or anything but a first line "PASS" is a failure.
 */
final class ClientTestRunner {
	static void run(String wanted) {
		Minecraft minecraft = Minecraft.getInstance();
		TestClient test = new TestClient(minecraft);
		LogWatch log = LogWatch.listen();
		List<String> report = new ArrayList<>();
		boolean passed = true;
		List<String> names = List.of(wanted.split(","));
		boolean all = wanted.startsWith("all");
		List<ClientScenario> scenarios = all ? share(wanted, Scenarios.all().stream().filter(ClientScenario::inAll).toList())
				: Scenarios.all().stream().filter(scenario -> names.contains(scenario.name())).toList();
		for (String name : names) {
			if (!all && scenarios.stream().noneMatch(scenario -> scenario.name().equals(name))) {
				passed = false;
				report.add("no scenario named " + name);
			}
		}
		for (ClientScenario scenario : scenarios) {
			test.scenario = scenario.name();
			test.layoutFaults.clear();
			log.take();
			try {
				prepare(test);
				useLanguage(test);
				if (scenario.ownWorld()) {
					TestWorld.create(test);
				}
				scenario.run(test);
				test.check(test.layoutFaults.isEmpty(), "layout: " + String.join("; ", test.layoutFaults));
				List<String> errors = log.take();
				test.check(errors.isEmpty(), "logged: " + String.join("; ", errors));
				report.add("ok " + scenario.name());
			} catch (Throwable failure) {
				passed = false;
				report.add("failed " + scenario.name() + ": " + failure);
				AppliedSynapse.LOGGER.error("Client test {} failed", scenario.name(), failure);
				screenshotFailure(test);
			}
			try {
				TestWorld.leave(test);
			} catch (Throwable failure) {
				passed = false;
				report.add("could not leave the world: " + failure);
				break;
			}
		}
		report.addFirst(passed ? "PASS" : "FAIL");
		report.forEach(line -> AppliedSynapse.LOGGER.info("clienttest: {}", line));
		try {
			Files.write(minecraft.gameDirectory.toPath().resolve("clienttest-result.txt"), report);
		} catch (IOException e) {
			AppliedSynapse.LOGGER.error("Could not write the client test result", e);
		}
		minecraft.execute(minecraft::stop);
	}

	/** Everything for "all"; for "all_2_4" the second of four shares, for runs side by side. */
	private static List<ClientScenario> share(String wanted, List<ClientScenario> scenarios) {
		String[] parts = wanted.split("_");
		if (parts.length != 3) {
			return scenarios;
		}
		int share = Integer.parseInt(parts[1]) - 1;
		int shares = Integer.parseInt(parts[2]);
		return IntStream.range(0, scenarios.size()).filter(i -> i % shares == share).mapToObj(scenarios::get).toList();
	}

	/** The language of the run; a scenario that switches it is put back for the next one. */
	private static void useLanguage(TestClient test) {
		GuideScenario.useLanguage(test, System.getProperty("applied_synapse.clienttest.lang", "en_us"));
	}

	/** Options that would otherwise pause, cover or make noise during a run. */
	private static void prepare(TestClient test) {
		test.client(() -> {
			var options = test.minecraft.options;
			options.pauseOnLostFocus = false;
			options.onboardAccessibility = false;
			options.tutorialStep = TutorialSteps.NONE;
			options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
			options.guiScale().set(2);
			// Minecraft's "Force Unicode Font" has other widths for every letter.
			options.forceUnicodeFont().set(Boolean.getBoolean("applied_synapse.clienttest.unicode"));
			test.minecraft.getTutorial().setStep(TutorialSteps.NONE);
			test.minecraft.resizeGui();
			test.minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("Applied Synapse client test"));
		});
	}

	private static void screenshotFailure(TestClient test) {
		try {
			test.screenshot("failure");
		} catch (Throwable ignored) {
			// The game may be in no state to draw; the log already has the real failure.
		}
	}

	private ClientTestRunner() {
	}
}
