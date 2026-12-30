package com.fiw.synapse.client.hud;

/** What the crosshair can say about the thing in the middle of the view. */
enum Aim {
	NONE,
	/** A block the held item can mine. */
	GOOD,
	/** A block that would drop nothing, or not break. */
	BAD,
	BREAKING,
	MOB,
	/** The attack is charging. */
	CHARGING,
	/** A bow, crossbow or trident is drawn. */
	DRAWING,
	PLACE,
	/** Something that opens or answers to a click. */
	USE,
	/** A network device the server has not told about yet. */
	DEVICE,
	DEVICE_ONLINE,
	DEVICE_NO_POWER,
	DEVICE_NO_CHANNEL,
	/** A working device of this mod. */
	OURS,
	TERMINAL,
	CRAFTING,
	HARVEST,
	PROBLEM;

	/** The aim now, with how far it has come for those that fill up. */
	record Now(Aim aim, float progress) {
		static Now of(Aim aim) {
			return new Now(aim, 0);
		}
	}
}
