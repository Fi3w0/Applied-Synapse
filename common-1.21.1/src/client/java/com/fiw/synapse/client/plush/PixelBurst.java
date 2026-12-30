package com.fiw.synapse.client.plush;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** One glowing square of the burst that leaves the Fi3w0 plush: it floats up, jumps and flickers like a glitch. */
public final class PixelBurst extends TextureSheetParticle {
	/** Its only pixel is a white square, the fifth of eight in both directions. */
	private static final ResourceLocation SPRITE = ResourceLocation.withDefaultNamespace("generic_0");
	private static final float PIXEL_START = 4.25F / 8;
	private static final float PIXEL_END = 4.75F / 8;
	/** The mint of the visor, twice as often, and the violet of fluix. */
	private static final int[] COLORS = { 0x5CF2C6, 0xB4FFE6, 0x5CF2C6, 0xA66BFF };
	private static final double HEAD = 0.76;
	/** Clear of the hair, so that no square is cut by it. */
	private static final double RADIUS = 0.42;
	private static final int FULL_BRIGHT = 0xF000F0;

	private final float size;

	private PixelBurst(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
		super(level, x, y, z);
		setSprite(sprite);
		int color = COLORS[random.nextInt(COLORS.length)];
		setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
		// Three sizes, so that it reads as pixels and not as dust.
		size = 0.012F * (1 + random.nextInt(3));
		quadSize = size;
		lifetime = 16 + random.nextInt(14);
		friction = 0.86F;
		gravity = 0;
		hasPhysics = false;
	}

	/** Shows the burst over the plush at this place, with fewer squares when the player wants fewer particles. */
	public static void show(Level level, BlockPos pos) {
		if (!(level instanceof ClientLevel client)) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (!(minecraft.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)) {
			return;
		}
		TextureAtlasSprite sprite = atlas.getSprite(SPRITE);
		int count = switch (minecraft.options.particles().get()) {
			case ALL -> 26;
			case DECREASED -> 12;
			case MINIMAL -> 5;
		};
		var random = client.getRandom();
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double x = Math.cos(angle);
			double z = Math.sin(angle);
			var pixel = new PixelBurst(client, pos.getX() + 0.5 + x * RADIUS,
					pos.getY() + HEAD + (random.nextDouble() - 0.5) * 0.36, pos.getZ() + 0.5 + z * RADIUS, sprite);
			double speed = 0.01 + random.nextDouble() * 0.03;
			pixel.setParticleSpeed(x * speed, 0.02 + random.nextDouble() * 0.045, z * speed);
			minecraft.particleEngine.add(pixel);
		}
	}

	@Override
	public void tick() {
		super.tick();
		yd += 0.002;
		int left = lifetime - age;
		if (age > 4 && random.nextInt(7) == 0) {
			// A jump without a way in between: the last place moves along.
			double jump = (random.nextInt(2) * 2 - 1) * 0.045;
			setPos(x + jump, y, z);
			xo = x;
		}
		setAlpha(left < 12 && random.nextInt(3) == 0 ? 0.15F : Math.min(1, left / 8F));
		quadSize = left < 5 ? size * 0.5F : size;
	}

	@Override
	protected int getLightColor(float partialTick) {
		return FULL_BRIGHT;
	}

	@Override
	protected float getU0() {
		return sprite.getU(PIXEL_START);
	}

	@Override
	protected float getU1() {
		return sprite.getU(PIXEL_END);
	}

	@Override
	protected float getV0() {
		return sprite.getV(PIXEL_START);
	}

	@Override
	protected float getV1() {
		return sprite.getV(PIXEL_END);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
