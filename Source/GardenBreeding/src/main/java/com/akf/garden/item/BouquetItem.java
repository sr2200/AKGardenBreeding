package com.akf.garden.item;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.component.BouquetData;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 花束（設計書 5.10）：切り花 3〜5本を紙で包んだもの（{@code ak_garden:bouquet}）。名前は組み合わせの種類で変わる（「そろいの花束」など）。
 * 花瓶に挿して飾る・品評会の花束の部に出す・売る。ばらせない。
 */
public class BouquetItem extends Item {
	public BouquetItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		BouquetData data = stack.get(ModDataComponents.BOUQUET);
		if (data == null || data.flowers().isEmpty()) return super.getName(stack);
		return Component.translatable("item.ak_garden.bouquet." + Bouquets.style(data).id());
	}

	/** 作った時：進捗「花束をどうぞ」（設計書 6.2）。 */
	@Override
	public void onCraftedBy(ItemStack stack, Player player) {
		super.onCraftedBy(stack, player);
		if (player instanceof ServerPlayer sp) GardenAlmanac.event(sp.level().getServer(), sp.getUUID(), GardenAlmanac.BOUQUET);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		Bouquets.describe(stack.get(ModDataComponents.BOUQUET), true, tooltip);
	}
}
