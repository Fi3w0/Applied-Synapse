package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.opengl.GL33C;

import com.fiw.synapse.AppliedSynapse;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Times whole frames as they are really drawn: on the graphics card between two of its own time
 * stamps, and on the render thread. {@link #compare} goes through the states in turn, several
 * times, so a card that changes its clock meets all of them alike.
 */
final class GpuMeter implements AutoCloseable {
	private static final int ROUNDS = 4;
	/** Time after a change of state that does not count: a hologram takes over a second to fold away. */
	private static final long SETTLE = 2_000_000_000L;
	private static final int FRAMES = 240;

	/** @param frame runs on the render thread before every frame */
	record State(String name, Runnable frame) {
	}

	private record Pending(int start, int end, Samples samples) {
	}

	private static final class Samples {
		private final List<Long> gpu = new ArrayList<>();
		private final List<Long> cpu = new ArrayList<>();
	}

	private final TestClient test;
	private final Deque<Pending> pending = new ArrayDeque<>();
	private Runnable frame = () -> {
	};
	private Samples samples;
	private int seen;
	private long settled;
	private int query;
	private long began;

	GpuMeter(TestClient test) {
		this.test = test;
		test.client(() -> {
			// The card slows its clock down when frames wait for the screen.
			test.minecraft.options.enableVsync().set(false);
			test.minecraft.options.framerateLimit().set(260);
			SDLVideo.SDL_SetWindowSize(test.minecraft.getWindow().handle(), 1920, 1080);
			NeoForge.EVENT_BUS.register(this);
		});
		test.waitTicks(10);
	}

	@SubscribeEvent
	void before(RenderFrameEvent.Pre event) {
		frame.run();
		query = GL33C.glGenQueries();
		GL33C.glQueryCounter(query, GL33C.GL_TIMESTAMP);
		began = System.nanoTime();
	}

	@SubscribeEvent
	void after(RenderFrameEvent.Post event) {
		if (query == 0) {
			return;
		}
		long cpu = System.nanoTime() - began;
		int end = GL33C.glGenQueries();
		GL33C.glQueryCounter(end, GL33C.GL_TIMESTAMP);
		boolean counts = samples != null && System.nanoTime() > settled;
		if (counts) {
			seen++;
			samples.cpu.add(cpu);
		}
		pending.add(new Pending(query, end, counts ? samples : null));
		query = 0;
		while (!pending.isEmpty()
				&& GL33C.glGetQueryObjecti(pending.peek().end, GL33C.GL_QUERY_RESULT_AVAILABLE) != 0) {
			Pending done = pending.remove();
			if (done.samples != null) {
				done.samples.gpu.add(GL33C.glGetQueryObjecti64(done.end, GL33C.GL_QUERY_RESULT)
						- GL33C.glGetQueryObjecti64(done.start, GL33C.GL_QUERY_RESULT));
			}
			GL33C.glDeleteQueries(done.start);
			GL33C.glDeleteQueries(done.end);
		}
	}

	/** Logs the middle frame of each state, and how much more it costs than the first. */
	void compare(String title, State... states) {
		Map<State, Samples> all = new LinkedHashMap<>();
		for (int round = 0; round < ROUNDS; round++) {
			for (State state : states) {
				Samples into = all.computeIfAbsent(state, key -> new Samples());
				test.client(() -> {
					frame = state.frame;
					samples = into;
					seen = 0;
					settled = System.nanoTime() + SETTLE;
				});
				test.waitClient(state.name, () -> seen >= FRAMES);
				test.client(() -> samples = null);
			}
		}
		test.client(() -> {
			var window = test.minecraft.getWindow();
			AppliedSynapse.LOGGER.info("GPU {}, {}x{}, {} fps", title, window.getWidth(), window.getHeight(),
					test.minecraft.getFps());
			double baseGpu = 0;
			double baseCpu = 0;
			for (var entry : all.entrySet()) {
				double gpu = middle(entry.getValue().gpu);
				double cpu = middle(entry.getValue().cpu);
				if (baseGpu == 0) {
					baseGpu = gpu;
					baseCpu = cpu;
				}
				AppliedSynapse.LOGGER.info(String.format(Locale.ROOT,
						"GPU   %-34s card %7.1f us (%+7.1f)   render thread %7.1f us (%+7.1f)", entry.getKey().name,
						gpu, gpu - baseGpu, cpu, cpu - baseCpu));
			}
		});
	}

	private static double middle(List<Long> nanos) {
		long[] sorted = nanos.stream().mapToLong(Long::longValue).toArray();
		Arrays.sort(sorted);
		return sorted[sorted.length / 2] / 1000.0;
	}

	@Override
	public void close() {
		test.client(() -> NeoForge.EVENT_BUS.unregister(this));
	}
}
