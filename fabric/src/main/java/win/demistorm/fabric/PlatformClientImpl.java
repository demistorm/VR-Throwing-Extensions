package win.demistorm.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
//? if <26.4 {
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
//?} else {
/*import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
*///?}
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
//? if <=1.21.1
//import net.minecraft.world.InteractionResultHolder;
import win.demistorm.VRThrowingExtensions;
import win.demistorm.client.VRThrowingExtensionsClient;
import win.demistorm.client.ThrownItemRenderer;
import win.demistorm.client.ThrownTNTRenderer;
import win.demistorm.client.ThrowCancels;
import win.demistorm.client.RemapBindings;
import win.demistorm.network.data.BloodParticleData;
import win.demistorm.network.data.BleedingParticleData;
import win.demistorm.network.data.ConfigSyncData;
import win.demistorm.ConfigHelper;

// Fabric client setup and networking
public class PlatformClientImpl implements ClientModInitializer {


    @Override
    @SuppressWarnings("deprecation") // EntityRendererRegistry going out of style apparently
    public void onInitializeClient() {
        // Register keybindings
        KeyBindingHelper.registerKeyBinding(RemapBindings.THROW);
        KeyBindingHelper.registerKeyBinding(RemapBindings.THROW_STACK);
        KeyBindingHelper.registerKeyBinding(RemapBindings.THROW_OFFHAND);

        // Set up client packet handling
        ClientPlayNetworking.registerGlobalReceiver(BufferPacket.ID, (payload, context) -> {
            payload.buffer().retain();
            context.client().execute(() -> {
                try {
                    handleBufferPacket(payload.buffer());
                } finally {
                    payload.buffer().release();
                }
            });
        });

        // Start client VR systems
        VRThrowingExtensionsClient.initializeClient();

        // Set up input cancellation
        registerClientInputEventHandlers();

        //? if >=26.4 {
        /*// Register projectile renderer
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, VRThrowingExtensions.THROWN_ITEM_TYPE, ThrownItemRenderer::new);

        // Register thrown primed TNT renderer
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, VRThrowingExtensions.THROWN_TNT_TYPE, ThrownTNTRenderer::new);
        *///?} else {
        // Register projectile renderer
        EntityRendererRegistry.register(VRThrowingExtensions.THROWN_ITEM_TYPE, ThrownItemRenderer::new);

        // Register thrown primed TNT renderer
        EntityRendererRegistry.register(VRThrowingExtensions.THROWN_TNT_TYPE, ThrownTNTRenderer::new);
        //?}

        // Handle join events (start config send timer)
        ClientPlayConnectionEvents.JOIN.register((handler, client, sender) -> {
            win.demistorm.client.VRThrowingExtensionsClient.startConfigSendTimer();
            VRThrowingExtensions.log.debug("Client joined server, starting config send timer");
        });

        // Handle disconnect events (restore local config)
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ConfigHelper.clientDisconnected();
            win.demistorm.client.VRThrowingExtensionsClient.resetConfigSendTimer();
            VRThrowingExtensions.log.debug("Client disconnected, restored local config and reset timer");
        });
    }

    
    // Process incoming packets
    private static void handleBufferPacket(RegistryFriendlyByteBuf buffer) {
        // Get packet type
        int packetId = buffer.readInt();

        // Need a player to process packets
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        // Handle each packet type
        switch (packetId) {
            case 4: // BloodParticleData
                BloodParticleData bloodData = new BloodParticleData(
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble()
                );
                VRThrowingExtensions.log.debug("[Client] Received blood particle packet ID 4 at ({}, {}, {})",
                    bloodData.posX(), bloodData.posY(), bloodData.posZ());
                win.demistorm.network.NetworkHandlers.handleBloodParticle(client.player, bloodData);
                break;

            case 5: // BleedingParticleData
                BleedingParticleData bleedingData = new BleedingParticleData(
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble()
                );
                VRThrowingExtensions.log.debug("[Client] Received bleeding particle packet ID 5 at ({}, {}, {})",
                    bleedingData.posX(), bleedingData.posY(), bleedingData.posZ());
                win.demistorm.network.NetworkHandlers.handleBleedingParticle(client.player, bleedingData);
                break;

            case 6: // ConfigSyncData
                int length = buffer.readVarInt();
                String json = buffer.readUtf(length);
                ConfigSyncData configData = new ConfigSyncData(json);
                win.demistorm.network.NetworkHandlers.handleConfigSync(client.player, configData);
                break;

            default:
                VRThrowingExtensions.log.warn("[Client] Received unknown packet ID: {}", packetId);
                break;
        }
    }

    // Stop vanilla actions during VR throwing
    private static void registerClientInputEventHandlers() {
        // Cancel block breaking while throwing
        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
            if (ThrowCancels.cancelBreaks()) {
                VRThrowingExtensions.log.debug("[VR Cancel] Block breaking cancelled due to throwing motion");
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // Cancel block placing while throwing
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (ThrowCancels.cancelUse()) {
                VRThrowingExtensions.log.debug("[VR Cancel] Block placing cancelled due to throwing motion");
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // Cancel item use while throwing
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (ThrowCancels.cancelUse()) {
                VRThrowingExtensions.log.debug("[VR Cancel] Item use cancelled due to throwing motion");
                //? if >=1.21.11
                return InteractionResult.FAIL;
                //? else
                //return InteractionResultHolder.fail(player.getItemInHand(hand));
            }
            //? if >=1.21.11
            return InteractionResult.PASS;
            //? else
            //return InteractionResultHolder.pass(player.getItemInHand(hand));
        });
    }
}