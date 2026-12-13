package com.artic.aia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Plays assets/animationinaction/sounds/rare_drop.ogg (declared in sounds.json) through Minecraft's sound engine. */
public final class SoundPlayer {
    private SoundPlayer() {}

    private static final Identifier RARE_DROP = Identifier.of("animationinaction", "rare_drop");
    private static final Identifier FALLBACK = Identifier.of("minecraft", "entity.player.levelup");
    public static volatile String lastStatus = "not played yet";

    public static void play(Rarity rarity) {
        if (!AIAConfig.sound || AIAConfig.volume <= 0.0f) {
            lastStatus = "sound is off in the config (or volume is 0)";
            return;
        }
        final MinecraftClient mc = MinecraftClient.getInstance();
        final float vol = AIAConfig.volume;
        mc.execute(() -> {
            try {
                SoundManager sm = mc.getSoundManager();
                if (sm.get(RARE_DROP) == null) {
                    lastStatus = "animationinaction:rare_drop is NOT registered, played vanilla fallback";
                    AIAConfig.log("sound: " + lastStatus);
                    sm.play(PositionedSoundInstance.master(SoundEvent.of(FALLBACK), 1.0f, 1.0f));
                    return;
                }
                sm.play(PositionedSoundInstance.master(SoundEvent.of(RARE_DROP), 1.0f, vol));
                lastStatus = "sent to the sound engine (volume " + vol + ")";
                AIAConfig.log("sound: " + lastStatus);
            } catch (Throwable t) {
                lastStatus = "FAILED: " + t;
                AIAConfig.log("sound failed: " + t);
                try {
                    mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvent.of(FALLBACK), 1.0f, 1.0f));
                } catch (Throwable ignored) {}
            }
        });
    }
}
