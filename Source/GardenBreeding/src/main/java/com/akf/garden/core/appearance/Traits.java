package com.akf.garden.core.appearance;

/** 見た目の形質の値（設計書 4.2.1）。{@code id()} は見た目のキー（設計書 5.2.3）に使う名前。 */
public final class Traits {
	private Traits() {
	}

	/** 濃さ：DD は濃い、Dd はふつう、dd は淡い。 */
	public enum Depth {
		PALE("pale"), NORMAL("normal"), DEEP("deep");

		private final String id;

		Depth(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Depth byId(String id) {
			for (Depth v : values()) if (v.id.equals(id)) return v;
			return null;
		}
	}

	/** 花の形：ss で八重。 */
	public enum Form {
		SINGLE("single"), DOUBLE("double");

		private final String id;

		Form(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Form byId(String id) {
			for (Form v : values()) if (v.id.equals(id)) return v;
			return null;
		}
	}

	/** 大きさ：L の数（0〜4）が 0〜1 は小、2 は中、3〜4 は大。 */
	public enum Size {
		SMALL("small"), MEDIUM("medium"), LARGE("large");

		private final String id;

		Size(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Size ofCount(int largeGenes) {
			return largeGenes <= 1 ? SMALL : largeGenes == 2 ? MEDIUM : LARGE;
		}

		/** {@code steps} 段ずらした大きさ（小・大の外には出ない）。 */
		public Size shifted(int steps) {
			int i = Math.max(0, Math.min(values().length - 1, ordinal() + steps));
			return values()[i];
		}

		public static Size byId(String id) {
			for (Size v : values()) if (v.id.equals(id)) return v;
			return null;
		}
	}

	/** 模様：pp で覆輪・ぼかし。 */
	public enum Pattern {
		PLAIN("plain"), PICOTEE("picotee");

		private final String id;

		Pattern(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Pattern byId(String id) {
			for (Pattern v : values()) if (v.id.equals(id)) return v;
			return null;
		}
	}

	/** 特別：G・Lu が1つでもあれば出る（両方あれば両方）。 */
	public enum Special {
		NONE("none", false, false), RAINBOW("rainbow", true, false), GLOW("glow", false, true), RAINBOW_GLOW("rainbow_glow", true, true);

		private final String id;
		private final boolean rainbow;
		private final boolean glow;

		Special(String id, boolean rainbow, boolean glow) {
			this.id = id;
			this.rainbow = rainbow;
			this.glow = glow;
		}

		public String id() {
			return id;
		}

		public boolean rainbow() {
			return rainbow;
		}

		public boolean glow() {
			return glow;
		}

		public static Special of(boolean rainbow, boolean glow) {
			return rainbow ? (glow ? RAINBOW_GLOW : RAINBOW) : (glow ? GLOW : NONE);
		}

		public static Special byId(String id) {
			for (Special v : values()) if (v.id.equals(id)) return v;
			return null;
		}
	}
}
