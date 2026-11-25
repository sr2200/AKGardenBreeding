package com.akf.garden.item;

import com.akf.garden.component.RibbonData;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** 品評会のリボン（設計書 7.5）：金・銀・銅・努力賞。説明に、回・部門・点数・お題を出す。 */
public class RibbonItem extends Item {
	public RibbonItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		RibbonData data = stack.get(ModDataComponents.RIBBON);
		if (data == null) return;
		tooltip.accept(Component.translatable("tooltip.ak_garden.ribbon", data.show(),
				Component.translatable("show.ak_garden.division." + data.division()), data.score()).withStyle(ChatFormatting.GRAY));
		data.theme().ifPresent(t -> tooltip.accept(Component.translatable("tooltip.ak_garden.ribbon.theme", t).withStyle(ChatFormatting.GOLD)));
	}
}
