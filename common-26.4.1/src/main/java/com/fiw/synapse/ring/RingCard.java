package com.fiw.synapse.ring;

/** The ring's function cards. Each one is a separate item and costs idle energy while active. */
public enum RingCard {
	AUTO_FEED("auto_feed_card"),
	HUD("hud_card"),
	ARROW_SUPPLY("arrow_supply_card"),
	TOTEM_BACKUP("totem_backup_card"),
	ROCKET_SUPPLY("rocket_supply_card"),
	QUICK_DEPOSIT("quick_deposit_card"),
	RECHARGE("recharge_card"),
	OVERFLOW("overflow_card"),
	LOADOUT("loadout_card"),
	LAMPLIGHTER("lamplighter_card");

	private final String id;

	RingCard(String id) {
		this.id = id;
	}

	/** Registry path of the card item, also used to store the card's on or off setting. */
	public String id() {
		return id;
	}
}
