package com.artic.aia;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AnimationInAction implements ClientModInitializer {
    public static final String MODID = "animationinaction";
    public static final String NAME = "Animation in Action";
    public static final String VERSION = "1.0.0";

    public static KeyBinding openKey;
    public static volatile boolean openGuiNextTick;
    public static final PickupDetector PICKUPS = new PickupDetector();

    @Override
    public void onInitializeClient() {
        AIAConfig.init(FabricLoader.getInstance().getConfigDir().toFile());
        DropCatalog.init();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.animationinaction.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.animationinaction"));

        final ChatDetector detector = new ChatDetector();
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) detector.onMessage(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
            detector.onMessage(message));

        // /pickupstash fills the inventory without opening a screen: never treat that as a drop
        ClientSendMessageEvents.COMMAND.register(command -> {
            if (command != null && command.trim().toLowerCase().startsWith("pickupstash")) PICKUPS.suppress(6000L);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> AiaCommand.register(dispatcher));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) openGuiNextTick = true;
            if (openGuiNextTick) {
                openGuiNextTick = false;
                if (!(client.currentScreen instanceof ConfigScreen)) client.setScreen(new ConfigScreen());
            }
            AnimationManager.INSTANCE.tick(client);
            PICKUPS.tick(client);
        });

        // In-game HUD: skipped while a screen is open and "show over menus" is on (the screen hook below draws then).
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.currentScreen != null && AIAConfig.aboveGui) return;
            AnimationManager.INSTANCE.draw(drawContext, drawContext.getScaledWindowWidth(), drawContext.getScaledWindowHeight());
        });

        // Drawn after every screen (inventory, chests, the config GUI itself, ...).
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) ->
            ScreenEvents.afterRender(screen).register((s, drawContext, mouseX, mouseY, tickDelta) -> {
                if (!AIAConfig.aboveGui) return;
                AnimationManager.INSTANCE.draw(drawContext, drawContext.getScaledWindowWidth(), drawContext.getScaledWindowHeight());
            }));
    }
}
