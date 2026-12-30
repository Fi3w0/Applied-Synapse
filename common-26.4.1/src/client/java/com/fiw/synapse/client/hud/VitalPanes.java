package com.fiw.synapse.client.hud;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudIcon;
import com.fiw.synapse.client.hud.draw.HudMesh;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Health and armour on a pane in the lower left corner, food (or the mount) and air in the lower
 * right. While all is well only a thin bar is left of each.
 */
final class VitalPanes {
	private static final int WIDTH = 84;
	private static final int HEIGHT = 34;
	private static final int MARGIN = 16;
	/** From the side of the screen to the inner edge of a pane. */
	static final int INNER_EDGE = MARGIN + WIDTH;
	private static final float SLOPE = 0.12F;
	/** Upper outer corner of a pane, above the lower edge of the screen. */
	private static final int TOP = 54;
	private static final float BAR = 72;
	private static int lastBubble;

	private VitalPanes() {
	}

	/** How much higher everything in the lower corners sits where the hotbar would reach them. */
	static int lift(int width) {
		return width / 2 - INNER_EDGE < HoloHotbar.REACH ? 24 : 0;
	}

	/** Upper edge of the panes above the lower edge of the screen. */
	static int top(int width) {
		return TOP + lift(width);
	}

	static void draw(HudCanvas canvas, Player player, @Nullable LivingEntity mount) {
		health(canvas, player);
		if (mount == null) {
			food(canvas, player);
		} else {
			mount(canvas, player, mount);
		}
	}

	private static void left(HudCanvas canvas, float open, Runnable content) {
		canvas.lean(MARGIN, canvas.height - top(canvas.width), SLOPE, () -> {
			canvas.fade(open, () -> Glass.vital(canvas, WIDTH, HEIGHT));
			content.run();
		});
	}

	private static void right(HudCanvas canvas, float open, Runnable content) {
		canvas.lean(canvas.width - MARGIN - WIDTH, canvas.height - top(canvas.width) + WIDTH * SLOPE, -SLOPE, () -> {
			canvas.fade(open, () -> Glass.vital(canvas, WIDTH, HEIGHT));
			content.run();
		});
	}

	/** The long bar at the foot of a pane; it is thin while the pane is closed. */
	private static void bar(HudCanvas canvas, float share, int color, float open, float light) {
		float height = 1.6F + 1.6F * open;
		canvas.rect(6, 28, BAR, height, HudMesh.fade(HudPalette.BACK, 0.45F));
		canvas.rect(6, 28, BAR, height, HudMesh.fade(HudPalette.HOLO, 0.16F));
		canvas.rect(6, 28, BAR * share, height, HudMesh.fade(color, light));
		canvas.rect(6 + BAR * share - 0.8F, 27, 1.2F, height + 2, HudMesh.fade(HudPalette.WHITE, light));
	}

	private static void health(HudCanvas canvas, Player player) {
		float health = player.getHealth();
		float max = Math.max(1, player.getMaxHealth());
		float absorption = player.getAbsorptionAmount();
		boolean low = health <= 4;
		float open = HudMotion.ease("health", health < max || absorption > 0 || HudMotion.vitalsRecent()
				|| HudSettings.showAll.getAsBoolean());
		float share = HudMotion.ease("health_share", Math.min(1, health / max));
		float light = low ? 0.72F + 0.28F * Mth.sin(HudMotion.time() * 9) : 1;
		HudIcon icon = HudIcon.HEART;
		int color = low ? HudPalette.PINK : HudPalette.ROSE;
		if (player.hasEffect(MobEffects.POISON)) {
			icon = HudIcon.HEART_POISON;
			color = HudPalette.POISON;
		} else if (player.hasEffect(MobEffects.WITHER)) {
			icon = HudIcon.HEART_WITHER;
			color = HudPalette.WITHER;
		} else if (player.isFullyFrozen()) {
			icon = HudIcon.HEART_FROZEN;
			color = HudPalette.FROST;
		}
		HudIcon heart = icon;
		int bar = color;
		left(canvas, open, () -> {
			bar(canvas, share, bar, open, light);
			canvas.fade(open, () -> {
				canvas.icon(heart, 11, 14);
				String points = Integer.toString(Mth.ceil(health));
				String extra = absorption > 0 ? "+" + Mth.ceil(absorption) : "";
				// Beside the armour there is room for two digits each; more go one over the other.
				boolean stacked = points.length() > 2 || extra.length() > 3;
				float size = stacked ? 1.1F : 1.7F;
				canvas.left(points, 20, 8 + 3.5F * (1.7F - size), size, low ? HudPalette.PINK : HudPalette.ICE);
				if (absorption > 0) {
					canvas.rect(6, 25.4F, BAR * Math.min(1, absorption / max), 1.4F, HudPalette.GOLD);
					canvas.left(extra, stacked ? 20 : 21 + canvas.width(points, size), stacked ? 2.5F : 5, 0.8F, HudPalette.GOLD);
				}
				int armor = player.getArmorValue();
				if (armor > 0) {
					canvas.icon(HudIcon.ARMOR, 57, 14);
					canvas.left(Integer.toString(armor), 65, 11, 1, HudPalette.ICE);
				}
			});
		});
	}

	private static void food(HudCanvas canvas, Player player) {
		int food = player.getFoodData().getFoodLevel();
		boolean hungry = food <= 6;
		float air = air(player);
		HeldFood held = HeldFood.of(player);
		boolean open = food < 14 || held != null || HudMotion.foodRecent() || air >= 0 || HudSettings.showAll.getAsBoolean();
		float shown = HudMotion.ease("food", open);
		float share = HudMotion.ease("food_share", food / 20F);
		float light = hungry ? 0.75F + 0.25F * Mth.sin(HudMotion.time() * 6) : 1;
		boolean spoiled = player.hasEffect(MobEffects.HUNGER);
		int color = spoiled ? HudPalette.HUNGER : hungry ? HudPalette.ORANGE : HudPalette.AMBER;
		right(canvas, shown, () -> {
			bar(canvas, share, color, shown, light);
			if (HudSettings.foodDetails) {
				foodDetails(canvas, player, held, shown);
			}
			canvas.fade(shown, () -> {
				canvas.icon(spoiled ? HudIcon.FOOD_HUNGER : HudIcon.FOOD, 11, 14);
				canvas.left(Integer.toString(food), 20, 8, 1.7F, HudPalette.ICE);
				air(canvas, air);
			});
		});
	}

	/** Saturation as a line over the bar; what the held food adds to both pulses. */
	private static void foodDetails(HudCanvas canvas, Player player, @Nullable HeldFood held, float shown) {
		int food = player.getFoodData().getFoodLevel();
		float saturation = Math.min(player.getFoodData().getSaturationLevel(), 20);
		canvas.fade(shown, () -> {
			canvas.rect(6, 25.4F, BAR * saturation / 20, 1.4F, HudPalette.GOLD);
			if (held == null) {
				return;
			}
			float pulse = 0.45F + 0.25F * Mth.sin(HudMotion.time() * 5);
			if (held.saturation() > saturation) {
				canvas.rect(6 + BAR * saturation / 20, 25.4F, BAR * (held.saturation() - saturation) / 20, 1.4F,
						HudMesh.fade(HudPalette.GOLD, pulse));
			}
			if (held.food() > 0) {
				canvas.rect(6 + BAR * food / 20, 28, BAR * held.food() / 20, 3.2F, HudMesh.fade(HudPalette.AMBER, pulse));
				canvas.left("+" + held.food(), 21 + canvas.width(Integer.toString(food), 1.7F), 5, 0.8F, HudPalette.GOLD);
			}
		});
	}

	/** As in vanilla, a mount's health stands where the food was. Also in creative, alone. */
	static void mount(HudCanvas canvas, Player player, LivingEntity mount) {
		float max = Math.max(1, mount.getMaxHealth());
		float share = HudMotion.ease("mount_share", Math.min(1, mount.getHealth() / max));
		float air = air(player);
		right(canvas, 1, () -> {
			bar(canvas, share, HudPalette.ROSE, 1, 1);
			canvas.icon(HudIcon.MOUNT, 11, 14);
			canvas.left(Integer.toString(Mth.ceil(mount.getHealth())), 20, 8, 1.7F, HudPalette.ICE);
			air(canvas, air);
		});
	}

	private static void air(HudCanvas canvas, float share) {
		if (share < 0) {
			return;
		}
		boolean low = share < 0.25F && Mth.sin(HudMotion.time() * 14) > 0;
		canvas.icon(HudIcon.AIR, 50, 14);
		canvas.rect(58, 12.5F, 20, 3, HudMesh.fade(HudPalette.BACK, 0.5F));
		canvas.rect(58, 12.5F, 20 * share, 3, low ? HudPalette.RED : HudPalette.AIR);
	}

	/** The share of air left when vanilla would show bubbles, else -1. Plays vanilla's pops. */
	private static float air(Player player) {
		int max = player.getMaxAirSupply();
		int air = Math.clamp(player.getAirSupply(), 0, max);
		boolean under = player.getFluidInteraction().isEyeInFluidMatching(player,
				(entity, type, height) -> !entity.canBreatheUnderFluid(type.value()));
		if (!under) {
			lastBubble = 0;
			if (air >= max) {
				return -1;
			}
		}
		int popping = Mth.ceil(air * 10F / max);
		if (under && Mth.ceil((air - 2) * 10F / max) != popping && lastBubble != popping) {
			lastBubble = popping;
			int empty = 10 - popping;
			player.playSound(SoundEvents.HUD_BUBBLE_POP, 0.5F + 0.1F * Math.max(0, empty - 2),
					1 + 0.1F * Math.max(0, empty - 4));
		}
		return air / (float) max;
	}
}
