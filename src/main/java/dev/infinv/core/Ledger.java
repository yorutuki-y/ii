package dev.infinv.core;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** 種類数も個数も上限なしの在庫表。Minecraftに依存しない。 */
public final class Ledger<K> {
	public static final class Entry<K> {
		public final long id;
		public final K key;
		private BigInteger count;

		private Entry(long id, K key, BigInteger count) {
			this.id = id;
			this.key = key;
			this.count = count;
		}

		public BigInteger count() {
			return count;
		}
	}

	private final Map<K, Entry<K>> byKey = new LinkedHashMap<>();
	private final Map<Long, Entry<K>> byId = new LinkedHashMap<>();
	private final Set<Long> dirty = new LinkedHashSet<>();
	private long nextId = 1;

	public void add(K key, BigInteger amount) {
		if (amount.signum() <= 0) return;
		Entry<K> e = byKey.get(key);
		if (e == null) {
			e = new Entry<>(nextId++, key, amount);
			byKey.put(key, e);
			byId.put(e.id, e);
		} else {
			e.count = e.count.add(amount);
		}
		dirty.add(e.id);
	}

	/** 最大 max 個を取り出し、実際に取り出せた数を返す。 */
	public int remove(long id, int max) {
		Entry<K> e = byId.get(id);
		if (e == null || max <= 0) return 0;
		int taken = e.count.min(BigInteger.valueOf(max)).intValueExact();
		e.count = e.count.subtract(BigInteger.valueOf(taken));
		if (e.count.signum() == 0) {
			byId.remove(id);
			byKey.remove(e.key);
		}
		dirty.add(id);
		return taken;
	}

	public Entry<K> get(long id) {
		return byId.get(id);
	}

	public Iterable<Entry<K>> entries() {
		return byId.values();
	}

	public int size() {
		return byId.size();
	}

	/** 前回の呼び出し以降に変化したID(削除されたものも含む)。 */
	public long[] drainDirty() {
		long[] ids = dirty.stream().mapToLong(Long::longValue).toArray();
		dirty.clear();
		return ids;
	}
}
