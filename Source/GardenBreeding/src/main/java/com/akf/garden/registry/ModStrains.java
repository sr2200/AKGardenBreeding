package com.akf.garden.registry;

import com.akf.garden.strain.Strain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 系統の一覧（設計書 4.2.3）。最初の版は4系統。 */
public final class ModStrains {
	private static final Map<String, Strain> BY_ID = new LinkedHashMap<>();

	public static final Strain TULIP = add(new Strain("tulip", ModBlocks.TULIP, ModItems.TULIP_PLANT, ModItems.TULIP_SEEDS,
			List.of("RybD-SLlPn-000001", "RYbD-SLlPn-000001", "rybD-SLlPn-000001", "Rybd-SLlPn-000001")));
	public static final Strain DAISY = add(new Strain("daisy", ModBlocks.DAISY, ModItems.DAISY_PLANT, ModItems.DAISY_SEEDS,
			List.of("rybD-SLlPn-000001", "rYbD-SLlPn-000001", "ryBD-SLlPn-000001", "rybd-SllPn-000001")));
	public static final Strain BELL = add(new Strain("bell", ModBlocks.BELL, ModItems.BELL_PLANT, ModItems.BELL_SEEDS,
			List.of("rybD-SllPn-000001", "RyBD-SLLPn-000001", "ryBD-SLlPn-000001")));
	public static final Strain ROSE = add(new Strain("rose", ModBlocks.ROSE, ModItems.ROSE_PLANT, ModItems.ROSE_SEEDS,
			List.of("RybD-SLlPn-000001", "RybD-sLLPn-000001", "Rybd-sLLPn-000001")));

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
