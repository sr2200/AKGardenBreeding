package com.akf.garden.item;

import com.akf.garden.almanac.GardenAlmanac;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * 品種の図鑑（設計書 5.2・6.4）：使うと、サーバーがその人の図鑑を送り、クライアントが図鑑の画面を開く。品種登録もその画面からする。
 */
public class AlmanacItem extends Item {
	public AlmanacItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) GardenAlmanac.open(serverPlayer);
		return InteractionResult.SUCCESS;
	}
}
