package com.fiw.synapse.crafting.queue;

/** Added to AE2's craft confirm menu: true when its Start button would queue the job. */
public interface QueueableMenu {
	boolean applied_synapse$queueable();
}
