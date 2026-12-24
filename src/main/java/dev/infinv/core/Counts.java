package dev.infinv.core;

import java.math.BigInteger;

public final class Counts {
	private static final String[] UNITS = {"", "k", "M", "G", "T", "P", "E"};

	private Counts() {
	}

	/** スロットに収まる短い表記。端数は切り捨て。 */
	public static String compact(BigInteger n) {
		String s = n.toString();
		if (s.length() <= 3) return s;
		int group = (s.length() - 1) / 3;
		if (group >= UNITS.length) {
			return s.charAt(0) + "e" + (s.length() - 1);
		}
		int head = s.length() - group * 3;
		String out = s.substring(0, head);
		if (head == 1 && s.charAt(1) != '0') out += "." + s.charAt(1);
		return out + UNITS[group];
	}

	/** 3桁区切りの正確な表記。 */
	public static String exact(BigInteger n) {
		String s = n.toString();
		StringBuilder b = new StringBuilder(s);
		for (int i = s.length() - 3; i > 0; i -= 3) b.insert(i, ',');
		return b.toString();
	}
}
