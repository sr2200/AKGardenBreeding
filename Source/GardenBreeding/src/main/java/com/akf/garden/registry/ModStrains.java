package com.akf.garden.registry;

import com.akf.garden.strain.Strain;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 系統の一覧（設計書 4.2.3）。最初の版は花の8系統と、品種の作物6つ。 */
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
	/** 形の特徴の強い花の系統（設計書 4.2.3）。もとの野生の花はそれぞれ1〜2種類。 */
	public static final Strain TORCHFLOWER = add(new Strain("torchflower", ModBlocks.TORCHFLOWER, ModItems.TORCHFLOWER_PLANT, ModItems.TORCHFLOWER_SEEDS,
			List.of("RYbD-SLlPn-000001")));
	public static final Strain PITCHER = add(new Strain("pitcher", ModBlocks.PITCHER, ModItems.PITCHER_PLANT, ModItems.PITCHER_SEEDS,
			List.of("ryBD-SLLPn-000001")));
	public static final Strain EYEBLOSSOM = add(new Strain("eyeblossom", ModBlocks.EYEBLOSSOM, ModItems.EYEBLOSSOM_PLANT, ModItems.EYEBLOSSOM_SEEDS,
			List.of("rybD-SLlPn-000001", "rybd-SllPn-000001")));
	public static final Strain CACTUS = add(new Strain("cactus", ModBlocks.CACTUS, ModItems.CACTUS_PLANT, ModItems.CACTUS_SEEDS,
			List.of("Rybd-SLlPn-000001")));

	/** 品種の作物（設計書 5.8）。株が無いので、株と種のアイテムはどちらも種。見本は野生の作物と同じ見た目。 */
	public static final Strain WHEAT = crop("wheat", ModBlocks.WHEAT, ModItems.WHEAT_SEEDS, "rYbD-SLlPn-000001");
	public static final Strain CARROT = crop("carrot", ModBlocks.CARROT, ModItems.CARROT_SEEDS, "RYbD-SLlPn-000001");
	public static final Strain POTATO = crop("potato", ModBlocks.POTATO, ModItems.POTATO_SEEDS, "rYbd-SLlPn-000001");
	public static final Strain BEETROOT = crop("beetroot", ModBlocks.BEETROOT, ModItems.BEETROOT_SEEDS, "RybD-SLlPn-000001");
	public static final Strain PUMPKIN = crop("pumpkin", ModBlocks.PUMPKIN, ModItems.PUMPKIN_SEEDS, "RYbD-SLlPn-000001");
	public static final Strain MELON = crop("melon", ModBlocks.MELON, ModItems.MELON_SEEDS, "rYBD-SLlPn-000001");

	private ModStrains() {
	}

	private static Strain crop(String id, com.akf.garden.block.BreedCropBlock block, com.akf.garden.item.GenomeItem seeds, String sample) {
		return add(new Strain(id, block, seeds, seeds, List.of(sample)));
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

	/** 花の系統だけ（品種の作物を除く）。 */
	public static List<Strain> flowers() {
		return BY_ID.values().stream().filter(s -> !s.isCrop()).toList();
	}

	public static void init() {
	}
}
