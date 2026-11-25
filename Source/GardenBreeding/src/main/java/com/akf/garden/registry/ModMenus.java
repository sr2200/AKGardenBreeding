package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.menu.BreedingBedMenu;
import com.akf.garden.menu.SeedShelfMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** 画面の中身の種類。開く時にブロックの場所を送る。 */
public final class ModMenus {
	public static final ExtendedMenuType<BreedingBedMenu, BlockPos> BREEDING_BED = Registry.register(
			BuiltInRegistries.MENU, AkGarden.id("breeding_bed"), new ExtendedMenuType<>(BreedingBedMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<SeedShelfMenu, BlockPos> SEED_SHELF = Registry.register(
			BuiltInRegistries.MENU, AkGarden.id("seed_shelf"), new ExtendedMenuType<>(SeedShelfMenu::new, BlockPos.STREAM_CODEC));

	private ModMenus() {
	}

	public static void init() {
	}
}
