package dev.infinv;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** 拡張アイテムで解放できる設備。保存には id を使う。 */
public enum Station {
	CRAFTING("crafting", Items.CRAFTING_TABLE),
	FURNACE("furnace", Items.FURNACE),
	BLAST_FURNACE("blast_furnace", Items.BLAST_FURNACE),
	SMOKER("smoker", Items.SMOKER),
	ANVIL("anvil", Items.ANVIL),
	SMITHING("smithing", Items.SMITHING_TABLE),
	STONECUTTER("stonecutter", Items.STONECUTTER),
	GRINDSTONE("grindstone", Items.GRINDSTONE),
	LOOM("loom", Items.LOOM),
	CARTOGRAPHY("cartography", Items.CARTOGRAPHY_TABLE),
	ENDER_CHEST("ender_chest", Items.ENDER_CHEST);

	public final String id;
	public final Item icon;

	Station(String id, Item icon) {
		this.id = id;
		this.icon = icon;
	}

	public int bit() {
		return 1 << ordinal();
	}
}
