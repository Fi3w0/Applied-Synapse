package com.fiw.synapse.neoforge.clienttest;

import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;

/**
 * What a scenario works with. Scenarios run on their own thread: {@link #client} and
 * {@link #server} hop to the game threads and wait for the answer.
 */
final class TestClient {
	/** Long enough for a first world load on a busy machine. */
	private static final long THREAD_SECONDS = 300;

	final Minecraft minecraft;
	final TestInput input = new TestInput(this);
	/** From every screenshot of the running scenario; the runner fails it at the end, with all of them. */
	final java.util.List<String> layoutFaults = new java.util.ArrayList<>();
	String scenario = "";

	TestClient(Minecraft minecraft) {
		this.minecraft = minecraft;
	}

	<T> T client(Supplier<T> task) {
		return get(minecraft.submit(task));
	}

	void client(Runnable task) {
		client(() -> {
			task.run();
			return null;
		});
	}

	/** Runs on the integrated server's thread. */
	<T> T server(java.util.function.Function<MinecraftServer, T> task) {
		MinecraftServer server = client(minecraft::getSingleplayerServer);
		check(server != null, "no integrated server");
		return get(server.submit(() -> task.apply(server)));
	}

	void onServer(java.util.function.Consumer<MinecraftServer> task) {
		server(server -> {
			task.accept(server);
			return null;
		});
	}

	void waitTicks(int count) {
		long end = ClientTestMod.ticks + count;
		while (ClientTestMod.ticks < end) {
			sleep();
		}
	}

	/** Waits for a condition read on the client thread; {@code what} names it in the failure. */
	void waitClient(String what, BooleanSupplier condition) {
		waitFor(what, () -> client(condition::getAsBoolean));
	}

	void waitServer(String what, java.util.function.Predicate<MinecraftServer> condition) {
		waitFor(what, () -> server(condition::test));
	}

	/** What a player sees change with the window size or the GUI scale option: the screen is built again. */
	void rebuildScreen() {
		for (int scale : new int[] { 1, 2 }) {
			client(() -> {
				minecraft.options.guiScale().set(scale);
				minecraft.resizeGui();
			});
			waitTicks(3);
		}
	}

	private void waitFor(String what, BooleanSupplier condition) {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
		while (!condition.getAsBoolean()) {
			check(System.nanoTime() < end, "timed out waiting for " + what);
			waitTicks(1);
		}
	}

	void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	/** Saves {@code screenshots/<scenario>-<name>.png} in the game directory and checks the layout, of the HUD too. */
	void screenshot(String name) {
		waitTicks(5);
		CompletableFuture<Void> saved = new CompletableFuture<>();
		String file = scenario + "-" + name + ".png";
		// Toasts (recipes, advancements) would cover the screen; a frame has to pass after it.
		client(() -> minecraft.gui.toastManager().clear());
		waitTicks(2);
		client(() -> Screenshot.grab(minecraft.gameDirectory, file, minecraft.gameRenderer.mainRenderTarget(), 1,
				message -> saved.complete(null)));
		get(saved);
		check(new File(minecraft.gameDirectory, "screenshots/" + file).length() > 0, "no screenshot " + file);
		for (String fault : LayoutChecks.faults(this)) {
			layoutFaults.add(name + ": " + fault);
		}
	}

	private static <T> T get(CompletableFuture<T> future) {
		try {
			return future.get(THREAD_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		} catch (java.util.concurrent.ExecutionException e) {
			if (e.getCause() instanceof AssertionError assertion) {
				throw assertion;
			}
			throw new IllegalStateException(e.getCause());
		} catch (java.util.concurrent.TimeoutException e) {
			throw new IllegalStateException("a game thread did not answer", e);
		}
	}

	private static void sleep() {
		try {
			Thread.sleep(10);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

	void hideHud(boolean hidden) {
		if (minecraft.gui.hud.isHidden() != hidden) {
			minecraft.gui.hud.toggle();
		}
	}
}
