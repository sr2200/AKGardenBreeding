package com.akf.garden.client.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Mod Menu の「設定」ボタン（設計書 8.3）。Mod Menu が入っている時だけ読まれる。YACL の画面のクラスは YACL も入っている時だけ
 * 触る（無ければボタンは出ない）。
 */
public class ModMenuIntegration implements ModMenuApi {
	private static final String YACL_MOD_ID = "yet_another_config_lib_v3";

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		if (!FabricLoader.getInstance().isModLoaded(YACL_MOD_ID)) return parent -> null;
		return ConfigScreen::create;
	}
}
