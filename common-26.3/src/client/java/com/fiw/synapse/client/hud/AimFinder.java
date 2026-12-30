package com.fiw.synapse.client.hud;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.AimPayload;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.parts.reporting.AbstractTerminalPart;

/** Finds out what the player aims at, from what the client knows and the server's {@link AimPayload}. */
final class AimFinder {
	/** Vanilla marks the attack charge only for weapons slower than this many ticks. */
	private static final float SLOW = 5;
	/** Whether a kind of block answers to a click with an empty hand. */
	private static final ClassValue<Boolean> ANSWERS = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			for (Class<?> at = type; at != null && at != BlockBehaviour.class; at = at.getSuperclass()) {
				try {
					at.getDeclaredMethod("useWithoutItem", BlockState.class, Level.class, BlockPos.class, Player.class,
							BlockHitResult.class);
					return true;
				} catch (NoSuchMethodException | LinkageError e) {
					// Not in this class; its parent may have it.
				}
			}
			return false;
		}
	};

	private AimFinder() {
	}

	static Aim.Now find(Minecraft minecraft, float partial) {
		LocalPlayer player = minecraft.player;
		float drawn = drawn(player, partial);
		if (drawn >= 0) {
			return new Aim.Now(Aim.DRAWING, drawn);
		}
		if (minecraft.gameMode.isDestroying()) {
			return new Aim.Now(Aim.BREAKING, Math.clamp((minecraft.gameMode.getDestroyStage() + 1) / 10F, 0, 1));
		}
		HitResult hit = minecraft.hitResult;
		float charge = minecraft.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR
				&& player.getCurrentItemAttackStrengthDelay() > SLOW ? player.getAttackStrengthScale(partial) : 1;
		if (hit instanceof EntityHitResult entity) {
			return entity(entity.getEntity(), charge);
		}
		if (charge < 1) {
			return new Aim.Now(Aim.CHARGING, charge);
		}
		if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
			return Aim.Now.of(block(minecraft, player, block));
		}
		return Aim.Now.of(Aim.NONE);
	}

	/** How far a bow, crossbow or trident is drawn, or -1 when none is. */
	private static float drawn(LocalPlayer player, float partial) {
		if (!player.isUsingItem()) {
			return CrossbowItem.isCharged(player.getMainHandItem()) ? 1 : -1;
		}
		ItemStack stack = player.getUseItem();
		float time = player.getTicksUsingItem(partial);
		if (stack.getItem() instanceof BowItem) {
			return BowItem.getPowerForTime((int) time);
		}
		if (stack.getItem() instanceof CrossbowItem) {
			return Math.min(1, time / CrossbowItem.getChargeDuration(stack, player));
		}
		return stack.getItem() instanceof TridentItem ? Math.min(1, time / TridentItem.THROW_THRESHOLD_TIME) : -1;
	}

	private static Aim.Now entity(Entity entity, float charge) {
		if (entity instanceof VehicleEntity || entity instanceof HangingEntity || entity instanceof AbstractVillager) {
			return Aim.Now.of(Aim.USE);
		}
		if (entity instanceof LivingEntity living && !living.isAlive()) {
			return Aim.Now.of(Aim.NONE);
		}
		return charge < 1 ? new Aim.Now(Aim.CHARGING, charge) : Aim.Now.of(Aim.MOB);
	}

	private static Aim block(Minecraft minecraft, LocalPlayer player, BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		Level level = player.level();
		AimPayload.Kind known = RingView.aim().pos().equals(pos) ? RingView.aim().kind() : AimPayload.Kind.NOTHING;
		if (known == AimPayload.Kind.PROBLEM || isProblem(level, pos)) {
			return Aim.PROBLEM;
		}
		BlockState state = level.getBlockState(pos);
		if (level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host) {
			Aim device = device(host, state, hit, known);
			if (device != null) {
				return device;
			}
		}
		if (known == AimPayload.Kind.HARVEST) {
			return Aim.HARVEST;
		}
		ItemStack held = player.getMainHandItem();
		boolean ignores = player.isSecondaryUseActive() && !(held.isEmpty() && player.getOffhandItem().isEmpty());
		if (!ignores && answers(state)) {
			return Aim.USE;
		}
		if (player.blockActionRestricted(level, pos, minecraft.gameMode.getPlayerMode())) {
			return Aim.NONE;
		}
		if (held.getItem() instanceof BlockItem) {
			return Aim.PLACE;
		}
		if (player.hasInfiniteMaterials()) {
			return Aim.GOOD;
		}
		return player.hasCorrectToolForDrops(state) && state.getDestroyProgress(player, level, pos) > 0 ? Aim.GOOD
				: Aim.BAD;
	}

	private static boolean isProblem(Level level, BlockPos pos) {
		NetworkMapPayload map = NetworkMapView.current();
		if (!map.active() || !map.dimension().equals(level.dimension())) {
			return false;
		}
		// Asked every frame, so without a stream.
		for (var marker : map.markers()) {
			if (marker.kind() == NetworkMarkerKind.PROBLEM && marker.x() == pos.getX() && marker.y() == pos.getY()
					&& marker.z() == pos.getZ()) {
				return true;
			}
		}
		return false;
	}

	/** Null for a facade, which is only a block to look at. */
	@Nullable
	private static Aim device(IInWorldGridNodeHost host, BlockState state, BlockHitResult hit,
			AimPayload.Kind known) {
		IPart part = null;
		if (host instanceof IPartHost parts) {
			part = parts.selectPartWorld(hit.getLocation()).part;
			if (part == null) {
				return null;
			}
		}
		boolean ours = (part == null ? BuiltInRegistries.BLOCK.getKey(state.getBlock())
				: BuiltInRegistries.ITEM.getKey(part.getPartItem().asItem())).getNamespace()
				.equals(AppliedSynapse.MOD_ID);
		boolean terminal = part instanceof AbstractTerminalPart;
		return switch (known) {
			case NO_POWER -> Aim.DEVICE_NO_POWER;
			case NO_CHANNEL -> Aim.DEVICE_NO_CHANNEL;
			case CRAFTING -> Aim.CRAFTING;
			case ONLINE -> ours ? Aim.OURS : terminal ? Aim.TERMINAL : Aim.DEVICE_ONLINE;
			default -> Aim.DEVICE;
		};
	}

	private static boolean answers(BlockState state) {
		Block block = state.getBlock();
		return switch (block) {
			case FenceBlock fence -> false;
			case RedstoneWireBlock wire -> false;
			case LightBlock light -> false;
			case DoorBlock door -> door.type().canOpenByHand();
			case TrapDoorBlock door -> !state.is(Blocks.IRON_TRAPDOOR);
			case SweetBerryBushBlock bush -> state.getValue(SweetBerryBushBlock.AGE) > 1;
			case CaveVines vines -> CaveVines.hasGlowBerries(state);
			case JukeboxBlock jukebox -> state.getValue(JukeboxBlock.HAS_RECORD);
			default -> ANSWERS.get(block.getClass());
		};
	}
}
