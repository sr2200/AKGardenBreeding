package com.akf.garden.item;

import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 切り花（設計書 5.2）：見た目のキー（{@code ak_garden:variety}）だけを持ち、遺伝子は持たない。
 * 同じ見た目の切り花は重なる。名前は「チューリップの切り花」のように系統を入れる。
 */
public class CutFlowerItem extends Item {
	public CutFlowerItem(Properties properties) {
		super(properties);
	}

	public static VarietyKey variety(ItemStack stack) {
		return VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
	}

	@Override
	public Component getName(ItemStack stack) {
		VarietyKey key = variety(stack);
		if (key == null) return super.getName(stack);
		return Component.translatable("item.ak_garden.cut_flower.of", Component.translatable("strain.ak_garden." + key.strain()));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		VarietyKey key = variety(stack);
		if (key == null) return;
		tooltip.accept(FlowerText.describe(key));
		NamedVarieties.Named named = NamedVarieties.nameFor(key);
		if (named != null) tooltip.accept(named.name().copy().withStyle(ChatFormatting.GOLD));
		Integer registered = stack.get(ModDataComponents.REGISTERED);
		MutableComponent label = registered == null ? null : SyncedRegistry.label(registered);
		if (label != null) tooltip.accept(label);
	}
}
