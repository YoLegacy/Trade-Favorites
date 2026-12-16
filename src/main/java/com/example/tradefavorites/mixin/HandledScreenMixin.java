package com.example.tradefavorites.mixin;

import com.example.tradefavorites.compat.InputCompat;
import com.example.tradefavorites.trade.TradeScreenAccess;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every input / render hook lives on HandledScreen, because HandledScreen is guaranteed to DECLARE
 * render, mouseClicked and keyPressed. (A Mixin @Inject only matches methods declared on the target
 * class itself, never inherited ones, and MerchantScreen is not guaranteed to override all of them
 * in every Minecraft version.) Each hook does nothing unless the screen is our MerchantScreen
 * mixin target, which implements {@link TradeScreenAccess}.
 */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void tradefavorites$renderHead(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof TradeScreenAccess access) {
            access.tf$renderHead(context, mouseX, mouseY);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void tradefavorites$renderTail(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof TradeScreenAccess access) {
            access.tf$renderTail(context, mouseX, mouseY);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void tradefavorites$keyPressed(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof TradeScreenAccess access) {
            if (access.tf$handleKey(InputCompat.keyCode(input), InputCompat.keyModifiers(input))) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void tradefavorites$mouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof TradeScreenAccess access) {
            if (access.tf$handleMouse(InputCompat.mouseButton(click), InputCompat.clickModifiers(click), click.x(), click.y())) {
                cir.setReturnValue(true);
            }
        }
    }
}
