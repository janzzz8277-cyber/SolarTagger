package solartagger.mixin;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import solartagger.SolarTagger;

@Mixin(PlayerTabOverlay.class)
public class TabMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void solartagger$tab(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        if (SolarTagger.inTab) cir.setReturnValue(SolarTagger.tagTab(info.getProfile().name(), cir.getReturnValue()));
    }
}
