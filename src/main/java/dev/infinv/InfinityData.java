package dev.infinv;

import dev.infinv.core.Ledger;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.recipe.RecipeType;
import net.minecraft.server.network.ServerPlayerEntity;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** プレイヤー1人分のデータ。プレイヤーの.datファイルに一緒に保存される。 */
public final class InfinityData {
	public final Ledger<ItemKey> storage = new Ledger<>();
	public final VirtualFurnace furnace = new VirtualFurnace(RecipeType.SMELTING, 1);
	public final VirtualFurnace blastFurnace = new VirtualFurnace(RecipeType.BLASTING, 2);
	public final VirtualFurnace smoker = new VirtualFurnace(RecipeType.SMOKING, 2);
	public int unlocked;
	/** 解放状態をクライアントへ送り直す必要があるか。 */
	public boolean unlockedDirty;

	/** 読めなかったデータ(削除されたModのアイテムなど)。捨てずにそのまま書き戻す。 */
	private final List<NbtCompound> unreadable = new ArrayList<>();

	public boolean has(Station station) {
		return (unlocked & station.bit()) != 0;
	}

	public void unlock(Station station) {
		unlocked |= station.bit();
		unlockedDirty = true;
	}

	public void add(ItemStack stack) {
		if (!stack.isEmpty()) {
			storage.add(ItemKey.of(stack), BigInteger.valueOf(stack.getCount()));
		}
	}

	public void tick(ServerPlayerEntity player) {
		furnace.tick(player);
		blastFurnace.tick(player);
		smoker.tick(player);
	}

	public NbtCompound write() {
		NbtCompound root = new NbtCompound();
		NbtList items = new NbtList();
		for (Ledger.Entry<ItemKey> e : storage.entries()) {
			NbtCompound entry = new NbtCompound();
			entry.put("item", e.key.toStack(1).writeNbt(new NbtCompound()));
			entry.putByteArray("count", e.count().toByteArray());
			items.add(entry);
		}
		for (NbtCompound raw : unreadable) items.add(raw.copy());
		root.put("items", items);

		NbtCompound stations = new NbtCompound();
		for (Station s : Station.values()) {
			if (has(s)) stations.putBoolean(s.id, true);
		}
		root.put("stations", stations);
		root.put("furnace", furnace.write());
		root.put("blast_furnace", blastFurnace.write());
		root.put("smoker", smoker.write());
		return root;
	}

	public void read(NbtCompound root) {
		NbtList items = root.getList("items", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < items.size(); i++) {
			NbtCompound entry = items.getCompound(i);
			try {
				ItemStack stack = ItemStack.fromNbt(entry.getCompound("item"));
				byte[] count = entry.getByteArray("count");
				if (stack.isEmpty() || count.length == 0) {
					unreadable.add(entry.copy());
				} else {
					storage.add(ItemKey.of(stack), new BigInteger(count));
				}
			} catch (RuntimeException e) {
				InfInv.LOGGER.error("Could not read a stored item; keeping it as is", e);
				unreadable.add(entry.copy());
			}
		}
		NbtCompound stations = root.getCompound("stations");
		for (Station s : Station.values()) {
			if (stations.getBoolean(s.id)) unlocked |= s.bit();
		}
		furnace.read(root.getCompound("furnace"));
		blastFurnace.read(root.getCompound("blast_furnace"));
		smoker.read(root.getCompound("smoker"));
	}
}
