package dev.armorcustomizer.mixin;

import dev.armorcustomizer.render.StyleManager;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Same hook as on 1.21.11. UNVERIFIED on 26.3: the method exists (confirmed), but its exact parameter list
 * was not checked against the 26.3 jar. If the build or game reports an "invalid descriptor", adjust the
 * parameters here to match HumanoidMobRenderer#extractHumanoidRenderState in the 26.3 sources.
 */
@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void armorcustomizer$restyle(LivingEntity entity, HumanoidRenderState state,
                                                float partialTick, ItemModelResolver resolver, CallbackInfo ci) {
        StyleManager.applyToRenderState(entity, state);
    }
}
