package com.serilum.flowermimics.mixin;

import com.serilum.flowermimics.util.Reference;
import net.minecraft.world.entity.monster.Shulker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Shulker.class, priority = 1001)
public class ShulkerMixin {
	@Inject(method = "hitByShulkerBullet()V", at = @At(value = "HEAD"), cancellable = true)
	private void hitByShulkerBullet(CallbackInfo ci) {
		Shulker shulker = (Shulker)(Object)this;
		if (shulker.entityTags().contains(Reference.MOD_ID + ".mimic")) {
			ci.cancel();
		}
	}
}
