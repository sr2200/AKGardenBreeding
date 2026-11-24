package com.akf.garden.registry;

import com.akf.garden.strain.Strain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** 系統の一覧。最初の版はチューリップ形だけ（設計書 14章 段階2）。 */
public final class ModStrains {
	private static final Map<String, Strain> BY_ID = new LinkedHashMap<>();

	public static final Strain TULIP = add(new Strain("tulip", ModBlocks.TULIP, ModItems.TULIP_PLANT, ModItems.TULIP_SEEDS));

	private ModStrains() {
	}

	private static Strain add(Strain strain) {
		BY_ID.put(strain.id(), strain);
		return strain;
	}

	public static Strain byId(String id) {
		return BY_ID.get(id);
	}

	public static Collection<Strain> all() {
		return BY_ID.values();
	}

	public static void init() {
	}
}
