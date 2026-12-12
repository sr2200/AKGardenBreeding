package com.akf.garden.mixin;

import com.akf.garden.item.FlowerCrownItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 花冠（設計書 5.10）：花冠をかぶっている人を、ミツバチが狙わない。 */
@Mixin(Mob.class)
public abstract class MobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity akGarden$crownCalmsBees(LivingEntity target) {
		if ((Object) this instanceof Bee && FlowerCrownItem.wears(target)) return null;
		return target;
	}
}
