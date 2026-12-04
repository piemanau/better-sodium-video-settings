package com.limeshulkerbox.bsvsb.mixin;

import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;
import org.apache.commons.lang3.ArrayUtils;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Modifier;
import java.util.List;

@Mixin(VideoOptionsScreen.class)
public abstract class MixinVideoOptionsScreen extends GameOptionsScreen {
    @Unique
    private static final Logger BSVSB_LOGGER = LogUtils.getLogger();

    public MixinVideoOptionsScreen(Screen parent, GameOptions gameOptions, Text title) {
        super(parent, gameOptions, title);
    }

    @Inject(method = "getOptions", at = @At("RETURN"), cancellable = true)
    private static void removeChunkBuilderButton(GameOptions gameOptions, CallbackInfoReturnable<SimpleOption<?>[]> cir) {
        var value = cir.getReturnValue();
        value = ArrayUtils.removeElement(value, gameOptions.getChunkBuilderMode());
        cir.setReturnValue(value);
    }

    @Inject(method = "init", at = @At("HEAD"))
    void mixinInit(CallbackInfo callbackInfo) {
        this.addDrawableChild(new ButtonWidget.Builder(Text.translatable("text.bettersodiumvideosettings.sodiumvideosettings"), (button) -> {
            openSodiumOptionsScreen(FabricLoader.getInstance().isModLoaded("reeses-sodium-options"));
        }).dimensions(this.width / 2 + 5, this.height - 27, 150, 20).build());
    }

    @Unique
    private void openSodiumOptionsScreen(boolean useReesesOptions) {
        if (this.client == null) {
            BSVSB_LOGGER.warn("Cannot open Sodium video settings before the client screen is initialized");
            return;
        }

        try {
            var sodiumScreenClass = Class.forName("me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI");
            var createScreen = sodiumScreenClass.getMethod("createScreen", Screen.class);
            if (!Modifier.isStatic(createScreen.getModifiers()) || !Screen.class.isAssignableFrom(createScreen.getReturnType())) {
                throw new NoSuchMethodException("Expected a public static SodiumOptionsGUI.createScreen(Screen) returning Screen");
            }

            if (!(createScreen.invoke(null, this) instanceof Screen screen)) {
                throw new IllegalStateException("SodiumOptionsGUI.createScreen(Screen) did not return a screen");
            }

            // Sodium can return its configuration recovery screen instead of the options GUI.
            if (useReesesOptions && sodiumScreenClass.isInstance(screen)) {
                var pagesField = sodiumScreenClass.getDeclaredField("pages");
                pagesField.setAccessible(true);
                if (!(pagesField.get(screen) instanceof List<?> pages)) {
                    throw new IllegalStateException("SodiumOptionsGUI.pages did not contain a list");
                }
                var reesesScreenClass = Class.forName("me.flashyreese.mods.reeses_sodium_options.client.gui.SodiumVideoOptionsScreen").asSubclass(Screen.class);
                screen = reesesScreenClass.getConstructor(Screen.class, List.class).newInstance(this, pages);
            }

            this.client.setScreen(screen);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            BSVSB_LOGGER.error("Failed to open Sodium video settings (Reese's loaded: {})", useReesesOptions, e);
        }
    }

    @ModifyConstant(method = "init", constant = @Constant(intValue = 100, ordinal = 0))
    private int modifyDonePos(int input) {
        return 155;
    }

    @ModifyConstant(method = "init", constant = @Constant(intValue = 200, ordinal = 0))
    private int modifyDoneWidth(int input) {
        return 150;
    }
}
