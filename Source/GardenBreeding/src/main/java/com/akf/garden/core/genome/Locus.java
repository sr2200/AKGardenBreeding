package com.akf.garden.core.genome;

/**
 * 遺伝子の場所（設計書 4.2）。宣言の順が染色体の中の並びの順で、{@link #ordinal()} が1組の中での通し番号になる。
 * 保存では {@link #id()} を使う（順番を変えても古いデータを読めるように）。
 */
public enum Locus {
	RED("red", ChromosomeType.COLOR, GeneKind.BINARY, "R", "r"),
	YELLOW("yellow", ChromosomeType.COLOR, GeneKind.BINARY, "Y", "y"),
	BLUE("blue", ChromosomeType.COLOR, GeneKind.BINARY, "B", "b"),
	DEPTH("depth", ChromosomeType.COLOR, GeneKind.BINARY, "D", "d"),

	FORM("form", ChromosomeType.SHAPE, GeneKind.BINARY, "S", "s"),
	SIZE1("size1", ChromosomeType.SHAPE, GeneKind.BINARY, "L", "l"),
	SIZE2("size2", ChromosomeType.SHAPE, GeneKind.BINARY, "L", "l"),
	PATTERN("pattern", ChromosomeType.SHAPE, GeneKind.BINARY, "P", "p"),
	SPECIAL("special", ChromosomeType.SHAPE, GeneKind.SPECIAL, null, null),

	HEAT("heat", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null),
	COLD("cold", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null),
	DRY("dry", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null),
	WET("wet", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null),
	SHADE("shade", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null),
	HARDINESS("hardiness", ChromosomeType.ADAPT, GeneKind.LEVEL, null, null);

	/** 1組の遺伝子の数。 */
	public static final int COUNT = values().length;

	/** 特別の遺伝子の値。 */
	public static final int SPECIAL_NONE = 0;
	public static final int SPECIAL_RAINBOW = 1;
	public static final int SPECIAL_GLOW = 2;

	private static final String[] SPECIAL_SYMBOLS = {"n", "G", "Lu"};

	private final String id;
	private final ChromosomeType chromosome;
	private final GeneKind kind;
	private final String dominantSymbol;
	private final String recessiveSymbol;

	Locus(String id, ChromosomeType chromosome, GeneKind kind, String dominantSymbol, String recessiveSymbol) {
		this.id = id;
		this.chromosome = chromosome;
		this.kind = kind;
		this.dominantSymbol = dominantSymbol;
		this.recessiveSymbol = recessiveSymbol;
	}

	public String id() {
		return id;
	}

	public ChromosomeType chromosome() {
		return chromosome;
	}

	public GeneKind kind() {
		return kind;
	}

	/** 染色体の中での位置（0 から）。 */
	public int index() {
		return ordinal() - chromosome.start();
	}

	/** 見た目の遺伝子か（適応の遺伝子でない）。 */
	public boolean isAppearance() {
		return chromosome != ChromosomeType.ADAPT;
	}

	/** 遺伝子の記号（R / r、n / G / Lu、適応は数字）。 */
	public String symbol(int value) {
		return switch (kind) {
			case BINARY -> value == 1 ? dominantSymbol : recessiveSymbol;
			case SPECIAL -> SPECIAL_SYMBOLS[value];
			case LEVEL -> Integer.toString(value);
		};
	}

	/** 記号から値を読む。読めない時は -1。 */
	public int parseSymbol(String symbol) {
		switch (kind) {
			case BINARY -> {
				if (symbol.equals(dominantSymbol)) return 1;
				if (symbol.equals(recessiveSymbol)) return 0;
				return -1;
			}
			case SPECIAL -> {
				for (int i = 0; i < SPECIAL_SYMBOLS.length; i++) {
					if (SPECIAL_SYMBOLS[i].equals(symbol)) return i;
				}
				return -1;
			}
			default -> {
				if (symbol.length() != 1) return -1;
				int v = symbol.charAt(0) - '0';
				return kind.isValid(v) ? v : -1;
			}
		}
	}

	public static Locus byId(String id) {
		for (Locus locus : values()) {
			if (locus.id.equals(id)) return locus;
		}
		return null;
	}
}
