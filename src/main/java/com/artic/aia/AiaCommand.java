package com.artic.aia;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class AiaCommand {
    private AiaCommand() {}

    private static final String USAGE = "/aia [test <id> [rarity] | sound | debug]";

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(build("aia"));
        dispatcher.register(build("animationinaction"));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> build(String name) {
        return ClientCommandManager.literal(name)
            .executes(ctx -> { AnimationInAction.openGuiNextTick = true; return 1; })
            .then(ClientCommandManager.literal("test")
                .executes(ctx -> { test("warden_heart", null); return 1; })
                .then(ClientCommandManager.argument("id", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (DropEntry d : DropCatalog.ALL) builder.suggest(d.id);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> { test(StringArgumentType.getString(ctx, "id"), null); return 1; })
                    .then(ClientCommandManager.argument("rarity", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (Rarity r : Rarity.values()) builder.suggest(r.name().toLowerCase());
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            test(StringArgumentType.getString(ctx, "id"), StringArgumentType.getString(ctx, "rarity"));
                            return 1;
                        }))))
            .then(ClientCommandManager.literal("debug")
                .executes(ctx -> {
                    AIAConfig.debug = !AIAConfig.debug;
                    AIAConfig.save();
                    say("Chat logging is now " + (AIAConfig.debug ? "\u00a7aON" : "\u00a7cOFF")
                        + "\u00a7f -> " + AIAConfig.logFile.getPath());
                    return 1;
                }))
            .then(ClientCommandManager.literal("sound")
                .executes(ctx -> {
                    SoundPlayer.play(Rarity.LEGENDARY);
                    say("Sound requested. Sound enabled: " + AIAConfig.sound + ", volume: " + AIAConfig.volume
                        + " (check your Master volume slider too)");
                    Thread t = new Thread(() -> {
                        try { Thread.sleep(400L); } catch (InterruptedException ignored) {}
                        MinecraftClient.getInstance().execute(() -> say("Result: " + SoundPlayer.lastStatus));
                    }, "AIA-sound-status");
                    t.setDaemon(true);
                    t.start();
                    return 1;
                }));
    }

    private static void test(String id, String rarityName) {
        DropEntry d = DropCatalog.byId(id);
        if (d == null) {
            say("\u00a7cUnknown id. Press Tab after /aia test to see all ids.");
            return;
        }
        Rarity r = d.override != null ? d.override : d.defaultRarity;
        if (rarityName != null) {
            for (Rarity x : Rarity.values()) if (x.name().equalsIgnoreCase(rarityName)) r = x;
        }
        AnimationManager.INSTANCE.submit(d, d.name, r, true);
    }

    static void say(String s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.inGameHud.getChatHud().addMessage(Text.literal("\u00a7b[Animation in Action] \u00a7f" + s));
        }
    }
}
