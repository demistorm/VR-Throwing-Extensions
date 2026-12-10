package win.demistorm.neoforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
//? if <26.4 {
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//?} else {
/*import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
*///?}
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import win.demistorm.ThrownProjectileEntity;
import win.demistorm.ThrownTNTEntity;
import win.demistorm.VRThrowingExtensions;
import win.demistorm.client.ThrownTNTRenderer;
import win.demistorm.network.Network;

import static win.demistorm.VRThrowingExtensions.log;

// NeoForge mod entry point
@Mod("vr_throwing_extensions")
public class VRThrowingExtensionsNeoForge {

    public VRThrowingExtensionsNeoForge(IEventBus modEventBus) {
        log.info("VR Throwing Extensions (NEOFORGE) starting!");

        // Set up networking
        modEventBus.addListener((RegisterPayloadHandlersEvent event) -> {
            final PayloadRegistrar registrar = event.registrar("vr_throwing_extensions").optional();

            //? if >=1.21.11 {
            // Register bidirectional packet with separate handlers for each direction
            registrar.playBidirectional(
                    BufferPacket.TYPE,
                    BufferPacket.STREAM_CODEC,
                    // Handler for SERVERBOUND (packets received on SERVER from client)
                    (packet, context) -> handleServerPacket(packet.buffer(), context),
                    // Handler for CLIENTBOUND (packets received on CLIENT from server)
                    (packet, context) -> context.enqueueWork(() ->
                            ClientSetup.handleNetworkPacket(packet.buffer()))
            );
            //?} else {
            /*// Register packet handlers
            registrar.playBidirectional(BufferPacket.TYPE, BufferPacket.STREAM_CODEC,
                (packet, context) -> {
                    if (context.flow().isClientbound()) {
                        // Server to client packets
                        if (FMLEnvironment.getDist().isClient()) {
                            ClientSetup.handleNetworkPacket(packet.buffer());
                        }
                    } else {
                        // Client to server packets
                        handleServerPacket(packet.buffer(), context);
                    }
                });
            *///?}

            log.info("Registered NeoForge network handlers in constructor");
        });

        // Register entities
        modEventBus.addListener(this::registerEntities);

        // Register renderer (client only)
        if (FMLEnvironment.getDist().isClient()) {
            modEventBus.addListener(this::registerEntityRenderers);
            // Register keybindings
            modEventBus.addListener(ClientSetup::registerKeyMappings);
        }

        // Check for VR backend (optional)
        String backend = win.demistorm.client.VRAbstraction.backendName();
        if (backend != null) {
            log.info("{} detected! VR throwing enabled.", backend);
        } else {
            log.info("No VR backend found, VR throwing disabled.");
        }

        // Run common setup
        VRThrowingExtensions.initialize();

        // Start networking
        Network.initialize();

        // Set up client side
        if (FMLEnvironment.getDist().isClient()) {
            ClientSetup.doClientSetup();
            // Register config screen
            NeoForgeConfigScreen.register();
        }

        log.info("VR Throwing Extensions (NEOFORGE) initialization complete!");
    }

    // Add entities using NeoForge registration
    private void registerEntities(RegisterEvent event) {
        // Create thrown projectile entity
        Identifier entityLocation = Identifier.fromNamespaceAndPath("vr_throwing_extensions", "generic_thrown_item");

        if (event.getRegistryKey() == Registries.ENTITY_TYPE) {
            event.register(Registries.ENTITY_TYPE, entityLocation, () -> {
                VRThrowingExtensions.THROWN_ITEM_TYPE = EntityType.Builder.<ThrownProjectileEntity>of(ThrownProjectileEntity::new, MobCategory.MISC)
                        .sized(0.25f, 0.25f)
                        .clientTrackingRange(64)
                        .updateInterval(5) // Update 4 times per second
                        //? if >=1.21.11
                        .build(ResourceKey.create(Registries.ENTITY_TYPE, entityLocation));
                        //? else
                        //.build("vr_throwing_extensions:generic_thrown_item");
                return VRThrowingExtensions.THROWN_ITEM_TYPE;
            });

            log.info("Registered entity type: {}", entityLocation);

            // Create thrown primed TNT entity
            Identifier tntEntityLocation = Identifier.fromNamespaceAndPath("vr_throwing_extensions", "thrown_primed_tnt");

            event.register(Registries.ENTITY_TYPE, tntEntityLocation, () -> {
                VRThrowingExtensions.THROWN_TNT_TYPE = EntityType.Builder.<ThrownTNTEntity>of(ThrownTNTEntity::new, MobCategory.MISC)
                        .sized(0.98f, 0.98f)
                        .clientTrackingRange(64)
                        .updateInterval(5)
                        //? if >=1.21.11
                        .build(ResourceKey.create(Registries.ENTITY_TYPE, tntEntityLocation));
                        //? else
                        //.build("vr_throwing_extensions:thrown_primed_tnt");
                return VRThrowingExtensions.THROWN_TNT_TYPE;
            });

            log.info("Registered entity type: {}", tntEntityLocation);
        }
    }

    // Register renderer (client only)
    //? if >=26.4 {
    /*// Renderers moved to the vanilla client registry
    private void registerEntityRenderers(RegisterEvent event) {
        if (event.getRegistryKey() != ClientRegistries.ENTITY_RENDERER) return;

        Registry<EntityRendererProvider<?>> renderers = event.getRegistry(ClientRegistries.ENTITY_RENDERER);
        EntityRendererProvider<ThrownProjectileEntity> thrownItem = win.demistorm.client.ThrownItemRenderer::new;
        EntityRendererProvider<ThrownTNTEntity> thrownTnt = ThrownTNTRenderer::new;

        Registry.register(renderers, Identifier.fromNamespaceAndPath("vr_throwing_extensions", "generic_thrown_item"), thrownItem);
        Registry.register(renderers, Identifier.fromNamespaceAndPath("vr_throwing_extensions", "thrown_primed_tnt"), thrownTnt);

        log.info("Registered thrown item and TNT renderers for NeoForge");
    }
    *///?} else {
    private void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // Client-side only
        if (FMLEnvironment.getDist().isClient() && VRThrowingExtensions.THROWN_ITEM_TYPE != null) {
            event.registerEntityRenderer(VRThrowingExtensions.THROWN_ITEM_TYPE,
                    win.demistorm.client.ThrownItemRenderer::new);
            log.info("Registered thrown item renderer for NeoForge");
        }

        if (FMLEnvironment.getDist().isClient() && VRThrowingExtensions.THROWN_TNT_TYPE != null) {
            event.registerEntityRenderer(VRThrowingExtensions.THROWN_TNT_TYPE,
                ThrownTNTRenderer::new);
            log.info("Registered thrown primed TNT renderer for NeoForge");
        }
    }
    //?}

    // Process client packets
    private void handleServerPacket(RegistryFriendlyByteBuf buffer, IPayloadContext context) {
        context.enqueueWork(() -> {
            // Check if entities are ready (NeoForge timing)
            if (VRThrowingExtensions.THROWN_ITEM_TYPE == null) {
                VRThrowingExtensions.log.error("[NeoForge] THROWN_ITEM_TYPE is null when processing packet! Entity registration may not be complete.");
                return;
            }

            ServerPlayer player = (ServerPlayer) context.player();

            // Handle packet with network system
            Network.INSTANCE.handlePacket(player, buffer);
        });
    }
}