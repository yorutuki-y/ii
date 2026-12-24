package dev.infinv.client;

import dev.infinv.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** サーバーから届いた在庫の写し。表示にだけ使う。 */
public final class ClientStore {
	public record Entry(long id, ItemStack stack, BigInteger count) {
	}

	private static final Map<Long, Entry> ENTRIES = new LinkedHashMap<>();
	private static int unlocked;
	private static List<Entry> view = new ArrayList<>();
	private static boolean viewDirty = true;
	private static String search = "";
	private static boolean sortByCount;

	private ClientStore() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Net.SYNC, (client, handler, buf, sender) -> {
			boolean reset = buf.readBoolean();
			int stations = buf.readVarInt();
			int n = buf.readVarInt();
			List<Entry> changes = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				long id = buf.readVarLong();
				BigInteger count = new BigInteger(buf.readByteArray());
				changes.add(new Entry(id, buf.readItemStack(), count));
			}
			client.execute(() -> {
				if (reset) ENTRIES.clear();
				unlocked = stations;
				for (Entry e : changes) {
					if (e.count().signum() == 0) ENTRIES.remove(e.id());
					else ENTRIES.put(e.id(), e);
				}
				viewDirty = true;
			});
		});
	}

	public static void clear() {
		ENTRIES.clear();
		unlocked = 0;
		viewDirty = true;
	}

	public static int unlocked() {
		return unlocked;
	}

	public static String search() {
		return search;
	}

	public static void setSearch(String text) {
		search = text;
		viewDirty = true;
	}

	public static boolean sortByCount() {
		return sortByCount;
	}

	public static void toggleSort() {
		sortByCount = !sortByCount;
		viewDirty = true;
	}

	public static List<Entry> view() {
		if (viewDirty) {
			String q = search.toLowerCase(Locale.ROOT).trim();
			List<Entry> list = new ArrayList<>();
			for (Entry e : ENTRIES.values()) {
				if (q.isEmpty()
						|| e.stack().getName().getString().toLowerCase(Locale.ROOT).contains(q)
						|| Registries.ITEM.getId(e.stack().getItem()).toString().contains(q)) {
					list.add(e);
				}
			}
			if (sortByCount) {
				list.sort(Comparator.comparing(Entry::count).reversed());
			} else {
				list.sort(Comparator.comparingInt((Entry e) -> Registries.ITEM.getRawId(e.stack().getItem()))
						.thenComparingLong(Entry::id));
			}
			view = list;
			viewDirty = false;
		}
		return view;
	}

	public static void send(byte op, Consumer<PacketByteBuf> body) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeByte(op);
		body.accept(buf);
		ClientPlayNetworking.send(Net.ACTION, buf);
	}

	public static void send(byte op) {
		send(op, buf -> {
		});
	}
}
