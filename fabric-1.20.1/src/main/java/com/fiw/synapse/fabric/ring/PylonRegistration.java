package com.fiw.synapse.fabric.ring;


import com.fiw.synapse.fabric.Registers;
import com.fiw.synapse.pylon.ChargingPylonBlock;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;


/** Registry entries of the Charging Pylon. */
public final class PylonRegistration {
	public static void register() {
		var machine = Registers.machine("charging_pylon", ChargingPylonBlock::new, ChargingPylonBlockEntity::new);
		PylonContent.block = machine.block();
		PylonContent.blockEntity = machine.entity();
	}

	private PylonRegistration() {
	}
}
