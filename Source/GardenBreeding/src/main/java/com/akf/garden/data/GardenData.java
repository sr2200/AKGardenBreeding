package com.akf.garden.data;

import com.akf.garden.AkGarden;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.registry.ModStrains;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * データパックの読み込み（設計書 9章）。サーバーの起動時と {@code /reload} で読む。
 * 置き場所は {@code data/<名前空間>/ak_garden/<種類>/}。{@code strain}（系統ごとの決まり）・{@code wild}（野生の花）・{@code variety}（名前付き品種）・{@code theme}（品評会のお題）・
 * {@code color_map}（色の対応表）。
 */
public final class GardenData {
	private GardenData() {
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("color_map"), new Colors());
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("strain"), new Strain());
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("wild"), new Wild());
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("variety"), new Variety());
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("theme"), new Theme());
	}

	/** 色の対応表（{@code ak_garden/color_map}）。既定の表に、ファイルの名前の順に上書きする。 */
	private static final class Colors extends SimpleJsonResourceReloadListener<GardenColors.Definition> {
		Colors() {
			super(GardenColors.Definition.CODEC, FileToIdConverter.json(AkGarden.MOD_ID + "/color_map"));
		}

		@Override
		protected void apply(Map<Identifier, GardenColors.Definition> loaded, ResourceManager manager, ProfilerFiller profiler) {
			List<GardenColors.Definition> files = new ArrayList<>();
			loaded.keySet().stream().sorted().forEach(id -> files.add(loaded.get(id)));
			try {
				GardenColors.replace(GardenColors.build(files));
			} catch (RuntimeException e) {
				AkGarden.LOGGER.warn("Colour table: {}; the default table is used", e.getMessage());
				GardenColors.replace(null);
			}
			if (!files.isEmpty()) AkGarden.LOGGER.info("Loaded {} colour table files", files.size());
		}
	}

	/** 系統ごとの決まり（{@code ak_garden/strain}）。ファイルの名前が系統の名前。知らない系統は飛ばす。 */
	private static final class Strain extends SimpleJsonResourceReloadListener<StrainRules.Definition> {
		Strain() {
			super(StrainRules.Definition.CODEC, FileToIdConverter.json(AkGarden.MOD_ID + "/strain"));
		}

		@Override
		protected void apply(Map<Identifier, StrainRules.Definition> loaded, ResourceManager manager, ProfilerFiller profiler) {
			Map<String, StrainRules.Definition> rules = new LinkedHashMap<>();
			loaded.keySet().stream().sorted().forEach(id -> {
				if (ModStrains.byId(id.getPath()) == null) {
					AkGarden.LOGGER.warn("Strain rules {}: unknown strain {}, skipped", id, id.getPath());
					return;
				}
				rules.put(id.getPath(), loaded.get(id));
			});
			StrainRules.replace(rules);
			AkGarden.LOGGER.info("Loaded rules of {} strains", rules.size());
		}
	}

	/** 野生の花（{@code ak_garden/wild}）。同じブロックが2つのファイルにあれば、名前の順で後のファイルを使う。 */
	private static final class Wild extends SimpleJsonResourceReloadListener<WildFlowers.Definition> {
		Wild() {
			super(WildFlowers.Definition.CODEC, FileToIdConverter.json(AkGarden.MOD_ID + "/wild"));
		}

		@Override
		protected void apply(Map<Identifier, WildFlowers.Definition> loaded, ResourceManager manager, ProfilerFiller profiler) {
			Map<Block, WildFlowers.Wild> wild = new LinkedHashMap<>();
			loaded.keySet().stream().sorted().forEach(id -> {
				WildFlowers.Definition def = loaded.get(id);
				if (ModStrains.byId(def.strain()) == null) {
					AkGarden.LOGGER.warn("Wild flower {}: unknown strain {}, skipped", id, def.strain());
					return;
				}
				for (Identifier blockId : def.blocks()) {
					Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(blockId);
					if (block.isEmpty()) AkGarden.LOGGER.warn("Wild flower {}: unknown block {}, skipped", id, blockId);
					else wild.put(block.get(), def.toWild(id));
				}
			});
			WildFlowers.replace(wild);
			AkGarden.LOGGER.info("Loaded {} wild flowers", wild.size());
		}
	}

	/** 名前付き品種（{@code ak_garden/variety}）。知らない系統のものは飛ばす。 */
	private static final class Variety extends SimpleJsonResourceReloadListener<NamedVarieties.Definition> {
		Variety() {
			super(NamedVarieties.Definition.CODEC, FileToIdConverter.json(AkGarden.MOD_ID + "/variety"));
		}

		@Override
		protected void apply(Map<Identifier, NamedVarieties.Definition> loaded, ResourceManager manager, ProfilerFiller profiler) {
			List<NamedVarieties.Named> list = new ArrayList<>();
			loaded.forEach((id, def) -> {
				if (ModStrains.byId(def.key().strain()) == null) {
					AkGarden.LOGGER.warn("Named variety {}: unknown strain {}, skipped", id, def.key().strain());
					return;
				}
				if (def.condition().growth().pure() && "normal".equals(def.key().parts().get(com.akf.garden.core.appearance.VarietyPattern.DEPTH))) {
					AkGarden.LOGGER.warn("Named variety {}: pure with normal depth can never be found", id);
				}
				list.add(new NamedVarieties.Named(id, def.key(), def.name(), def.order(), def.condition().special(), def.condition().growth()));
			});
			NamedVarieties.replace(list);
			AkGarden.LOGGER.info("Loaded {} named varieties", list.size());
		}
	}

	/** 品評会のお題（{@code ak_garden/theme}）。 */
	private static final class Theme extends SimpleJsonResourceReloadListener<ShowThemes.Definition> {
		Theme() {
			super(ShowThemes.Definition.CODEC, FileToIdConverter.json(AkGarden.MOD_ID + "/theme"));
		}

		@Override
		protected void apply(Map<Identifier, ShowThemes.Definition> loaded, ResourceManager manager, ProfilerFiller profiler) {
			List<ShowThemes.Theme> list = new ArrayList<>();
			loaded.forEach((id, def) -> list.add(new ShowThemes.Theme(id, def.name(), def.goal(), def.biome().orElse(null), def.difficulty(),
					def.emblem().orElse(null))));
			ShowThemes.replace(list);
			AkGarden.LOGGER.info("Loaded {} show themes", list.size());
		}
	}
}
