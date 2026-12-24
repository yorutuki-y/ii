package dev.infinv;

import dev.infinv.core.Ledger;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

public final class Net {
	public static final Identifier ACTION = new Identifier("infinv", "action");
	public static final Identifier SYNC = new Identifier("infinv", "sync");

	public static final byte REQUEST_SYNC = 0;
	public static final byte TAKE = 1;
	public static final byte DEPOSIT_CURSOR = 2;
	public static final byte DEPOSIT_SLOT = 3;
	public static final byte DEPOSIT_ALL = 4;
	public static final byte OPEN = 5;

	public static final byte TAKE_STACK = 0;
	public static final byte TAKE_HALF = 1;
	public static final byte TAKE_TO_INVENTORY = 2;

	/** 1パケットの上限(1MiB)より十分小さく区切る。 */
	private static final int SPLIT_AT = 400_000;
	/** これより大きいNBTは表示用には送らない(本体はサーバーに残る)。 */
	private static final int MAX_DISPLAY_NBT = 200_000;

	private Net() {
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
			byte op = buf.readByte();
			long id = 0;
			int a = 0;
			int b = 0;
			switch (op) {
				case TAKE -> {
					id = buf.readVarLong();
					a = buf.readByte();
				}
				case DEPOSIT_CURSOR, OPEN -> a = buf.readByte();
				case DEPOSIT_SLOT -> {
					a = buf.readVarInt();
					b = buf.readVarInt();
				}
				default -> {
				}
			}
			long entryId = id;
			int first = a;
			int second = b;
			server.execute(() -> handle(player, op, entryId, first, second));
		});
	}

	private static void handle(ServerPlayerEntity player, byte op, long id, int a, int b) {
		if (!player.isAlive() || player.isSpectator()) return;
		InfinityData data = ((InfinityHolder) player).infinv$getData();
		if (op == REQUEST_SYNC) {
			sendAll(player, data);
			return;
		}
		// クリエイティブはインベントリの扱いが別で、アイテムが消える恐れがあるので操作しない
		if (player.isCreative()) return;

		ScreenHandler screen = player.currentScreenHandler;
		PlayerInventory inventory = player.getInventory();
		switch (op) {
			case TAKE -> take(player, data, id, a);
			case DEPOSIT_CURSOR -> {
				ItemStack cursor = screen.getCursorStack();
				if (cursor.isEmpty()) return;
				int amount = a == 1 ? 1 : cursor.getCount();
				data.add(cursor.copyWithCount(amount));
				cursor.decrement(amount);
			}
			case DEPOSIT_SLOT -> {
				if (screen.syncId != a || b < 0 || b >= screen.slots.size()) return;
				Slot slot = screen.slots.get(b);
				// 完成品スロットなどは対象外(材料の消費を飛ばしてしまうため)
				if (slot.inventory != inventory || !slot.hasStack() || !slot.canTakeItems(player)) return;
				data.add(slot.getStack());
				slot.setStack(ItemStack.EMPTY);
			}
			case DEPOSIT_ALL -> {
				// ホットバー(0-8)と装備は残す
				for (int i = PlayerInventory.getHotbarSize(); i < inventory.main.size(); i++) {
					data.add(inventory.main.get(i));
					inventory.main.set(i, ItemStack.EMPTY);
				}
			}
			case OPEN -> {
				if (a >= 0 && a < Station.values().length) Stations.open(player, Station.values()[a]);
				return;
			}
			default -> {
				return;
			}
		}
		inventory.markDirty();
		player.currentScreenHandler.syncState();
	}

	private static void take(ServerPlayerEntity player, InfinityData data, long id, int mode) {
		Ledger.Entry<ItemKey> entry = data.storage.get(id);
		if (entry == null) return;
		ItemStack one = entry.key.toStack(1);
		int max = entry.count().min(BigInteger.valueOf(one.getMaxCount())).intValue();
		ScreenHandler screen = player.currentScreenHandler;
		if (mode == TAKE_TO_INVENTORY) {
			ItemStack moving = entry.key.toStack(max);
			player.getInventory().insertStack(moving);
			data.storage.remove(id, max - moving.getCount());
		} else if (screen.getCursorStack().isEmpty()) {
			int amount = mode == TAKE_HALF ? (max + 1) / 2 : max;
			int taken = data.storage.remove(id, amount);
			screen.setCursorStack(one.copyWithCount(taken));
		}
	}

	public static void sendAll(ServerPlayerEntity player, InfinityData data) {
		data.storage.drainDirty();
		data.unlockedDirty = false;
		List<Long> ids = new ArrayList<>();
		for (Ledger.Entry<ItemKey> e : data.storage.entries()) ids.add(e.id);
		send(player, data, ids.stream().mapToLong(Long::longValue).toArray(), true);
	}

	public static void flush(ServerPlayerEntity player, InfinityData data) {
		long[] changed = data.storage.drainDirty();
		if (changed.length == 0 && !data.unlockedDirty) return;
		data.unlockedDirty = false;
		send(player, data, changed, false);
	}

	private static void send(ServerPlayerEntity player, InfinityData data, long[] ids, boolean reset) {
		int index = 0;
		do {
			PacketByteBuf body = PacketByteBufs.create();
			int n = 0;
			while (index < ids.length && body.writerIndex() < SPLIT_AT) {
				long id = ids[index++];
				Ledger.Entry<ItemKey> e = data.storage.get(id);
				body.writeVarLong(id);
				body.writeByteArray(e == null ? new byte[]{0} : e.count().toByteArray());
				body.writeItemStack(e == null ? ItemStack.EMPTY : displayStack(e.key));
				n++;
			}
			PacketByteBuf out = PacketByteBufs.create();
			out.writeBoolean(reset);
			out.writeVarInt(data.unlocked);
			out.writeVarInt(n);
			out.writeBytes(body);
			ServerPlayNetworking.send(player, SYNC, out);
			reset = false;
		} while (index < ids.length);
	}

	private static ItemStack displayStack(ItemKey key) {
		ItemStack stack = key.toStack(1);
		NbtCompound nbt = stack.getNbt();
		if (nbt != null && nbt.getSizeInBytes() > MAX_DISPLAY_NBT) stack.setNbt(null);
		return stack;
	}
}
