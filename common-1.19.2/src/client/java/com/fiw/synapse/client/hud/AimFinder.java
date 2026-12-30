package com.fiw.synapse.client.hud;

import com.fiw.synapse.mixin.client.MultiPlayerGameModeAccessor;
import net.minecraft.world.level.material.Material;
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
import net.minecraft.core.Registry;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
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
import net.minecraft.world.level.block.RedStoneWireBlock;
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
	private static final float SLOW = 5;
	private static final String[] USE_NAMES = { "use", "m_6227_", "method_9534" };
	private static final ClassValue<Boolean> ANSWERS = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			for (Class<?> at = type; at != null && at != BlockBehaviour.class; at = at.getSuperclass()) {
				for (String name : USE_NAMES) {
					try {
						at.getDeclaredMethod(name, BlockState.class, Level.class, BlockPos.class, Player.class,
								InteractionHand.class, BlockHitResult.class);
						return true;
					} catch (NoSuchMethodException | LinkageError e) {
						// Not in this class; its parent may have it.
					}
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
			return new Aim.Now(Aim.BREAKING, Mth.clamp(((MultiPlayerGameModeAccessor) minecraft.gameMode).synapse$destroyProgress(), 0, 1));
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

	private static float drawn(LocalPlayer player, float partial) {
		if (!player.isUsingItem()) {
			return CrossbowItem.isCharged(player.getMainHandItem()) ? 1 : -1;
		}
		ItemStack stack = player.getUseItem();
		float time = player.getTicksUsingItem() + partial;
		if (stack.getItem() instanceof BowItem) {
			return BowItem.getPowerForTime((int) time);
		}
		if (stack.getItem() instanceof CrossbowItem) {
			return Math.min(1, time / CrossbowItem.getChargeDuration(stack));
		}
		return stack.getItem() instanceof TridentItem ? Math.min(1, time / TridentItem.THROW_THRESHOLD_TIME) : -1;
	}

	private static Aim.Now entity(Entity entity, float charge) {
		if (entity instanceof Boat || entity instanceof AbstractMinecart || entity instanceof HangingEntity
				|| entity instanceof AbstractVillager) {
			return Aim.Now.of(Aim.USE);
		}
		if (entity instanceof LivingEntity living && !living.isAlive()) {
			return Aim.Now.of(Aim.NONE);
		}
		return charge < 1 ? new Aim.Now(Aim.CHARGING, charge) : Aim.Now.of(Aim.MOB);
	}

	private static Aim block(Minecraft minecraft, LocalPlayer player, BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		Level level = player.level;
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
		if (player.isCreative()) {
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
		for (var marker : map.markers()) {
			if (marker.kind() == NetworkMarkerKind.PROBLEM && marker.x() == pos.getX() && marker.y() == pos.getY()
					&& marker.z() == pos.getZ()) {
				return true;
			}
		}
		return false;
	}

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
		boolean ours = (part == null ? Registry.BLOCK.getKey(state.getBlock())
				: Registry.ITEM.getKey(part.getPartItem().asItem())).getNamespace()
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
		if (block instanceof FenceBlock || block instanceof RedStoneWireBlock || block instanceof LightBlock) {
			return false;
		}
		if (block instanceof DoorBlock door) {
			return door.defaultBlockState().getMaterial() != Material.METAL;
		}
		if (block instanceof TrapDoorBlock) {
			return !state.is(Blocks.IRON_TRAPDOOR);
		}
		if (block instanceof SweetBerryBushBlock) {
			return state.getValue(SweetBerryBushBlock.AGE) > 1;
		}
		if (block instanceof CaveVines) {
			return CaveVines.hasGlowBerries(state);
		}
		if (block instanceof JukeboxBlock) {
			return state.getValue(JukeboxBlock.HAS_RECORD);
		}
		return ANSWERS.get(block.getClass());
	}
}
