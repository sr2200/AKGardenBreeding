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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * データパックの読み込み（設計書 9章）。サーバーの起動時と {@code /reload} で読む。
 * 置き場所は {@code data/<名前空間>/ak_garden/<種類>/}。段階4では {@code wild}（野生の花）。
 */
public final class GardenData {
	private GardenData() {
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkGarden.id("wild"), new Wild());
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
					else wild.put(block.get(), def.toWild());
				}
			});
			WildFlowers.replace(wild);
			AkGarden.LOGGER.info("Loaded {} wild flowers", wild.size());
		}
	}
}
