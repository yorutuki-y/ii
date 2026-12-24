package dev.infinv;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

import java.util.Objects;

/** 「同じアイテム」の判定単位。種類とNBTが一致すればまとめる。 */
public final class ItemKey {
	private final Item item;
	private final NbtCompound nbt;

	private ItemKey(Item item, NbtCompound nbt) {
		this.item = item;
		this.nbt = nbt;
	}

	public static ItemKey of(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return new ItemKey(stack.getItem(), nbt == null ? null : nbt.copy());
	}

	public ItemStack toStack(int count) {
		ItemStack stack = new ItemStack(item, count);
		if (nbt != null) stack.setNbt(nbt.copy());
		return stack;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof ItemKey k && k.item == item && Objects.equals(k.nbt, nbt);
	}

	@Override
	public int hashCode() {
		return 31 * item.hashCode() + Objects.hashCode(nbt);
	}
}
