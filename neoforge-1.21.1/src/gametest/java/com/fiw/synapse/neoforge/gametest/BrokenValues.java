package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Breaks the values of a save one at a time and looks what else is gone after a load. */
final class BrokenValues {
	/** More than a packet takes for one text. */
	private static final String TOO_LONG = "x".repeat(40_000);

	/**
	 * A copy of a tag with one value in it broken.
	 *
	 * @param steps the keys (String) and list places (Integer) that lead to that value
	 */
	private record Broken(List<Object> steps, Tag wrong, Tag copy) {
		String name() {
			String value = wrong.toString();
			return steps + "=" + (value.length() > TOO_LONG.length() ? "too long" : value);
		}

		Broken inside(Object step, Tag outer) {
			List<Object> longer = new ArrayList<>(List.of(step));
			longer.addAll(steps);
			return new Broken(longer, wrong, outer);
		}
	}

	/**
	 * Loads and saves each broken copy. What stands beside the broken value has to be in the new save: the
	 * other values of the device, and the other entries of each list on the way to it.
	 *
	 * @param reload loads a tag as the world does and saves it again
	 */
	static List<String> lostWith(CompoundTag saved, UnaryOperator<CompoundTag> reload) {
		List<String> faults = new ArrayList<>();
		CompoundTag sound = reload.apply(saved.copy());
		if (!same(saved, sound)) {
			return List.of("the sound save changes to " + sound);
		}
		for (Broken broken : breakUp(saved)) {
			if (broken.steps().isEmpty()) {
				continue;
			}
			String name = broken.name();
			try {
				String lost = lostBeside(saved, reload.apply((CompoundTag) broken.copy()), broken.steps());
				if (lost != null) {
					faults.add(name + " cost " + lost);
				}
			} catch (RuntimeException e) {
				faults.add(name + " threw " + e);
			}
		}
		return faults;
	}

	/** Each broken copy of a save, by what is broken in it. */
	static Map<String, CompoundTag> copies(CompoundTag saved) {
		Map<String, CompoundTag> copies = new LinkedHashMap<>();
		for (Broken broken : breakUp(saved)) {
			if (!broken.steps().isEmpty()) {
				copies.put(broken.name(), (CompoundTag) broken.copy());
			}
		}
		return copies;
	}

	/** What is no longer there of everything beside the way {@code steps}, or null. */
	private static String lostBeside(Tag before, Tag after, List<Object> steps) {
		if (steps.isEmpty()) {
			return null;
		}
		Object step = steps.getFirst();
		List<Object> further = steps.subList(1, steps.size());
		if (before instanceof CompoundTag old && after instanceof CompoundTag now) {
			for (String key : old.getAllKeys()) {
				if (!key.equals(step) && !(now.contains(key) && same(old.get(key), now.get(key)))) {
					return key;
				}
			}
			return old.contains((String) step) && now.contains((String) step)
					? lostBeside(old.get((String) step), now.get((String) step), further) : null;
		}
		if (before instanceof ListTag old && after instanceof ListTag now && step instanceof Integer place) {
			List<Tag> left = new ArrayList<>(now);
			for (int i = 0; i < old.size(); i++) {
				Tag entry = old.get(i);
				if (i != place && !left.remove(left.stream().filter(tag -> same(entry, tag)).findFirst().orElse(null))) {
					return "entry " + i;
				}
			}
			return left.size() == 1 && place < old.size() ? lostBeside(old.get(place), left.getFirst(), further) : null;
		}
		return before.getId() == after.getId() ? null : "all of it";
	}

	/** Lists made from sets and maps are saved in any order. */
	static boolean same(Tag a, Tag b) {
		if (a instanceof ListTag one && b instanceof ListTag other) {
			List<Tag> left = new ArrayList<>(other);
			return one.size() == other.size() && one.stream()
					.allMatch(tag -> left.remove(left.stream().filter(entry -> same(tag, entry)).findFirst().orElse(null)));
		}
		if (a instanceof CompoundTag one && b instanceof CompoundTag other) {
			return one.getAllKeys().equals(other.getAllKeys())
					&& one.getAllKeys().stream().allMatch(key -> same(one.get(key), other.get(key)));
		}
		return a.equals(b);
	}

	private static List<Broken> breakUp(Tag tag) {
		List<Broken> all = new ArrayList<>();
		for (Tag wrong : wrong(tag)) {
			all.add(new Broken(List.of(), wrong, wrong));
		}
		if (tag instanceof CompoundTag compound) {
			for (String key : compound.getAllKeys()) {
				for (Broken inner : breakUp(compound.get(key))) {
					CompoundTag copy = compound.copy();
					copy.put(key, inner.copy());
					all.add(inner.inside(key, copy));
				}
			}
		} else if (tag instanceof ListTag list) {
			for (int i = 0; i < list.size(); i++) {
				for (Broken inner : breakUp(list.get(i))) {
					// A multi-entry NBT list has a single wire type on 1.21.1.
					if (list.size() > 1 && inner.copy().getId() != list.getElementType()) {
						continue;
					}
					ListTag copy = new ListTag();
					for (int j = 0; j < list.size(); j++) {
						copy.add(j == i ? inner.copy() : list.get(j).copy());
					}
					all.add(inner.inside(i, copy));
				}
			}
		}
		return all;
	}

	/** Another type, and for numbers and ids what is out of any range or not known any more. */
	private static List<Tag> wrong(Tag tag) {
		return switch (tag) {
			case NumericTag number -> List.of(StringTag.valueOf("x"), LongTag.valueOf(-1), LongTag.valueOf(0),
					LongTag.valueOf(Long.MAX_VALUE), LongTag.valueOf(Long.MIN_VALUE), IntTag.valueOf(Integer.MAX_VALUE),
					IntTag.valueOf(Integer.MIN_VALUE));
			case StringTag text -> List.of(IntTag.valueOf(-7), StringTag.valueOf(""), StringTag.valueOf("Not an id!"),
					StringTag.valueOf("gone_mod:gone"), StringTag.valueOf(TOO_LONG));
			default -> List.of(StringTag.valueOf("x"), IntTag.valueOf(-7), new CompoundTag(), new ListTag());
		};
	}

	private BrokenValues() {
	}
}
