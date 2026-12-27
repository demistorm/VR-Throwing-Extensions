package win.demistorm.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
//? if >=26.3
//import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import win.demistorm.ConfigHelper;
import win.demistorm.ModCompat;
import win.demistorm.ThrownProjectileEntity;
import win.demistorm.VRThrowingExtensions;
import win.demistorm.client.config.ClientOnlyConfig;

import java.util.Comparator;
import static win.demistorm.VRThrowingExtensions.log;

// Client throw logic
public class ThrowHelper {


    // Various literals (Main hand)
    private static boolean activeMain      = false;             // Throwing logic active
    private static boolean catchActiveMain = false;             // Catching logic active
    private static boolean useBindHeldMain  = false;            // Place/use keybind was held
    private static boolean playerCrouchedMain = false;          // Player was crouching when thrown
    private static boolean cancelBreakingMain = false;          // Cancels breaking after a certain speed
    private static ItemStack heldItemMain = ItemStack.EMPTY;    // Checks what item is in hand
    private static ThrownProjectileEntity targetProjectileMain = null; // The projectile being caught
    private static int ticksHeldMain  = 0;                      // How long trigger is pressed
    private static int catchTicksHeldMain = 0;                  // How long trigger is pressed for catching

    // Various literals (Offhand)
    private static boolean activeOff      = false;              // Throwing logic active
    private static boolean catchActiveOff = false;              // Catching logic active
    private static boolean useBindHeldOff  = false;             // Place/use keybind was held
    private static boolean playerCrouchedOff = false;           // Player was crouching when thrown
    private static boolean cancelBreakingOff = false;           // Cancels breaking after a certain speed
    private static ItemStack heldItemOff = ItemStack.EMPTY;     // Checks what item is in hand
    private static ThrownProjectileEntity targetProjectileOff = null; // The projectile being caught
    private static int ticksHeldOff  = 0;                       // How long trigger is pressed
    private static int catchTicksHeldOff = 0;                   // How long trigger is pressed for catching

    private static boolean swungMain = false;                   // Already swung for this main hand key press
    private static boolean swungOff = false;                    // Already swung for this offhand key press

    private static final TNTHelper tntHelper = new TNTHelper(); // TNT lighting tracker

    // Tracks which hand has priority for catching (null = no priority)
    private static InteractionHand allowedCatchHand = null;

    // Holds projectile and distance data for catch candidate selection
    private record ProjectileCatchCandidate(ThrownProjectileEntity projectile, double distance) {}

    // Tunables
    private static final double minThrowDistance        = 0.08; // Min arm movement to activate throw
    private static final int    maxPoseHistoryTicks     = 6;    // How many ticks to look back for velocity
    private static final double speedThreshold          = 0.10; // How fast you can move your arm before canceling block breaking

    // Velocity multiplier curve tunables
    private static final double weakVelThreshold = 0.06;        // Vel around this will be considered "weak" (below will not throw)
    private static final double strongVelThreshold = 0.30;      // Vel around this will be considered "strong"
    private static final double weakMultiplier = 3.5;           // Multiplier for weak throws
    private static final double strongMultiplier = 8.0;         // Multiplier for strong throws
    private static final double fishingRodVelocityBoost = 1.3;

    // Catching tunables
    static final double catchMaxDistance        = 3.0;          // Max distance to start catching (in blocks)
    static final double catchMagnetStrength     = 0.10;         // Magnetizing effect strength
    static final double catchCompletionDistance = 0.2;          // Distance to complete catch
    static final int    minCatchTicks           = 3;            // Minimum ticks to hold before catch completes

    // Thrower motion from position deltas
    private static Vec3 lastThrowerPos = null;
    private static Vec3 throwerDelta = Vec3.ZERO;

    // Tick processing is driven through VRAbstraction active vr backend

    // Main throwing mechanic (runs every VR tick)
    public static void processTick(LocalPlayer player) {
        if (player == null || !VRAbstraction.isVRPlayer(player)) return;

        // Throwing switched off (releases any hold or catch)
        if (!ClientOnlyConfig.ACTIVE.throwingEnabled) {
            cancelCatchMain();
            cancelCatchOff();
            resetMain();
            resetOff();
            ThrowCancels.setVr(false, false);
            return;
        }

        sampleThrowerMotion(player);

        boolean mainThrowPressed = RemapBindings.isThrowPressed();
        boolean offThrowPressed = RemapBindings.THROW_OFFHAND.isDown();
        boolean throwStackPressed = RemapBindings.isThrowStackPressed(); // Throw stack/null modifier keybind

        // Swing when throw key is first pressed
        if (mainThrowPressed && !swungMain) {
            player.swing(InteractionHand.MAIN_HAND);
            swungMain = true;
        }
        if (offThrowPressed && !swungOff) {
            player.swing(InteractionHand.OFF_HAND);
            swungOff = true;
        }

        // Reset allowed catch hand at start of each tick
        allowedCatchHand = null;

        // Check if both hands are trying to catch and handle collision
        if (mainThrowPressed && offThrowPressed) {
            Vec3 mainHandPos = VRAbstraction.handPosWorld(InteractionHand.MAIN_HAND);
            Vec3 offHandPos = VRAbstraction.handPosWorld(InteractionHand.OFF_HAND);

            if (mainHandPos != null && offHandPos != null) {
                ProjectileCatchCandidate mainCandidate = findNearestProjectileWithDistance(player, mainHandPos);
                ProjectileCatchCandidate offCandidate = findNearestProjectileWithDistance(player, offHandPos);

                // If both hands target the same projectile, closer hand wins
                if (mainCandidate != null && offCandidate != null &&
                    mainCandidate.projectile() == offCandidate.projectile()) {
                    if (mainCandidate.distance() < offCandidate.distance()) {
                        allowedCatchHand = InteractionHand.MAIN_HAND;
                    } else {
                        allowedCatchHand = InteractionHand.OFF_HAND;
                    }
                    log.debug("[VR Catch] Both hands targeting projectile {}, closer hand: {}",
                        mainCandidate.projectile().getId(), allowedCatchHand);
                }
            }
        }

        // Handle catching for both hands
        boolean mainHandCatching = throwCatching(player, mainThrowPressed, InteractionHand.MAIN_HAND);
        boolean offHandCatching = throwCatching(player, offThrowPressed, InteractionHand.OFF_HAND);
        if (mainHandCatching || offHandCatching) {
            return;
        }

        // Emit smoke particles from hand if TNT is lit
        if (tntHelper.isLit()) {
            tntHelper.emitSmokeParticles();
        }

        // Process main hand throwing
        processThrowHand(player, mainThrowPressed, throwStackPressed, InteractionHand.MAIN_HAND);

        // Process offhand throwing
        processThrowHand(player, offThrowPressed, throwStackPressed, InteractionHand.OFF_HAND);

        // Reset swing flags when keys are released
        if (!mainThrowPressed) swungMain = false;
        if (!offThrowPressed) swungOff = false;

        // Update ThrowCancels with this tick's cancel state
        ThrowCancels.setVr((activeMain && cancelBreakingMain) || catchActiveMain, activeMain);
    }

    // VR off, clear the VR cancel flags
    public static void processTickInactive() {
        ThrowCancels.setVr(false, false);
    }

    // Real per tick displacement, deltaMovement is friction scaled after the move
    public static void sampleThrowerMotion(LocalPlayer player) {
        Vec3 pos = player.position();
        if (lastThrowerPos != null) {
            Vec3 delta = pos.subtract(lastThrowerPos);
            throwerDelta = delta.lengthSqr() > 100.0 ? Vec3.ZERO : delta;
        }
        lastThrowerPos = pos;
    }

    // Only horizontal movement added unless in air
    public static Vec3 throwerMotion(LocalPlayer player) {
        return new Vec3(throwerDelta.x, player.onGround() ? 0.0 : throwerDelta.y, throwerDelta.z);
    }

    // Dynamic velocity multiplier with smooth curve
    private static double calculateVelocityMultiplier(double velocity) {
        // Below weak threshold → always weak multiplier
        if (velocity <= weakVelThreshold) {
            return weakMultiplier;
        }
        // Above strong threshold counts as a strong throw, not any stronger
        if (velocity >= strongVelThreshold) {
            return strongMultiplier;
        }

        // Interpolate between weak and strong
        double t = (velocity - weakVelThreshold) /
                (strongVelThreshold - weakVelThreshold);

        // Quadratic curve for a natural ramp
        t = t * t;

        return weakMultiplier + t * (strongMultiplier - weakMultiplier);
    }

    public static Vec3 boostedLaunchVelocity(ItemStack held, Vec3 velocity) {
        return held.getItem() instanceof FishingRodItem ? velocity.scale(fishingRodVelocityBoost) : velocity;
    }

    // Process throwing logic for a specific hand
    private static void processThrowHand(LocalPlayer player, boolean throwPressed, boolean throwStackPressed, InteractionHand hand) {
        boolean active = (hand == InteractionHand.MAIN_HAND) ? activeMain : activeOff;

        // When throw key is pressed, start tracking
        if (!active && throwPressed) {
            ItemStack held = player.getItemInHand(hand);
            if (ModCompat.throwingDisabled(held, player, player.isCrouching(), throwStackPressed)) return;

            // Check if holding TNT for special handling (only if feature enabled)
            boolean holdingTNT = ConfigHelper.ACTIVE.throwableTNT && held.is(Items.TNT);

            // Start TNT tracking if holding TNT
            if (holdingTNT) {
                tntHelper.startTracking(player, hand);
                log.debug("[VR Throw] Started tracking TNT with flint & steel in {}", hand);
            }

            // Activates throw states
            if (hand == InteractionHand.MAIN_HAND) {
                heldItemMain = held.copy();
                ticksHeldMain = 0;
                activeMain = true;
                useBindHeldMain = throwStackPressed;
                playerCrouchedMain = player.isCrouching();
                cancelBreakingMain = false;
                log.debug("[VR Throw] Hold trace started with item: {} in {}", heldItemMain, hand);
            } else {
                heldItemOff = held.copy();
                ticksHeldOff = 0;
                activeOff = true;
                useBindHeldOff = throwStackPressed;
                playerCrouchedOff = player.isCrouching();
                cancelBreakingOff = false;
                log.debug("[VR Throw] Hold trace started with item: {} in {}", heldItemOff, hand);
            }
        }

        // Holding throw key
        else if (active && throwPressed) {
            int ticksHeld = (hand == InteractionHand.MAIN_HAND) ? ticksHeldMain : ticksHeldOff;
            ticksHeld = Math.min(ticksHeld + 1, maxPoseHistoryTicks);
            if (hand == InteractionHand.MAIN_HAND) {
                ticksHeldMain = ticksHeld;
                useBindHeldMain |= throwStackPressed;
                playerCrouchedMain = player.isCrouching();
            } else {
                ticksHeldOff = ticksHeld;
                useBindHeldOff |= throwStackPressed;
                playerCrouchedOff = player.isCrouching();
            }

            // Check for swipe motion if tracking TNT
            if (tntHelper.isTracking()) {
                if (tntHelper.checkSwipeMotion(player)) {
                    if (VRThrowingExtensions.debugMode) {
                        player.displayClientMessage(Component.literal("TNT lit!"), true);
                    }
                    log.debug("[VR Throw] TNT lit via flint & steel swipe!");
                }
            }

            // Checks arm speed to determine if it should cancel block breaking
            boolean cancelBreaking = (hand == InteractionHand.MAIN_HAND) ? cancelBreakingMain : cancelBreakingOff;
            if (!cancelBreaking) {
                double speed = VRAbstraction.relativeSpeed(hand, 2);
                if (speed > speedThreshold) {
                    if (hand == InteractionHand.MAIN_HAND) {
                        cancelBreakingMain = true;
                    } else {
                        cancelBreakingOff = true;
                    }
                    log.debug("[VR Throw] speed threshold crossed, mining blocked in {}", hand);
                }
            }
        }

        // Released throw key, sends throw packet
        else if (active) {
            int ticksHeld = (hand == InteractionHand.MAIN_HAND) ? ticksHeldMain : ticksHeldOff;
            if (ticksHeld >= 5) {
                int usedTicks = Math.min(ticksHeld, maxPoseHistoryTicks);

                // Check how far the hand moved relative to the player over the hold duration
                Vec3 handMovement = VRAbstraction.relativeNetMovement(hand, usedTicks);

                if (handMovement != null) {
                    double relativeMovedDist = handMovement.length();

                    if (relativeMovedDist > minThrowDistance) {
                        // Get velocity relative to player (independent of player movement)
                        Vec3 relativeVel = VRAbstraction.relativeVelocity(hand, usedTicks);

                        if (relativeVel != null) {
                            double velLength = relativeVel.length();

                            if (velLength >= weakVelThreshold) {
                                // Get world space origin for the throw (where projectile spawns)
                                Vec3 origin = historicalHandPosition(player, hand);
                                double dynamicMultiplier = calculateVelocityMultiplier(velLength);
                                Vec3 launchVel = relativeVel.scale(dynamicMultiplier);
                                // Thrower motion adds to the throw like vanilla projectiles
                                Vec3 known = throwerMotion(player);
                                launchVel = launchVel.add(known);
                                launchVel = boostedLaunchVelocity(player.getItemInHand(hand), launchVel);
                                Vec3 assistedVel = AimHelper.applyAimAssist(player, origin, launchVel);

                                // InteractionHand rotation (world space)
                                Quaternionfc q = VRAbstraction.handRotation(hand);
                                Vector3f fwd = new Vector3f(0, 0, -1).rotate(q).normalize();
                                Vector3f up  = new Vector3f(0, 1,  0).rotate(q).normalize();
                                Vector3f projCtrlUp  = up .sub(new Vector3f(fwd).mul(up .dot(fwd))).normalize();
                                Vector3f projWorldUp = new Vector3f(0, 1, 0)
                                        .sub(new Vector3f(fwd).mul(fwd.y)).normalize();
                                float rollRad = projCtrlUp.angleSigned(projWorldUp, fwd);
                                float rollDeg = (float) Math.toDegrees(rollRad);

                                boolean useBindHeld = (hand == InteractionHand.MAIN_HAND) ? useBindHeldMain : useBindHeldOff;
                                boolean playerCrouched = (hand == InteractionHand.MAIN_HAND) ? playerCrouchedMain : playerCrouchedOff;

                                // Send throw to server
                                try {
                                    // Check if throwing lit TNT (only if feature enabled)
                                    if (ConfigHelper.ACTIVE.throwableTNT && tntHelper.isLit()) {
                                        // Send lit TNT throw packet
                                        ClientNetworkHelper.sendThrowTNTPacket(origin, assistedVel, rollDeg, hand);
                                        if (VRThrowingExtensions.debugMode) {
                                            player.displayClientMessage(Component.literal("Thrown lit TNT!"), true);
                                        }
                                        log.debug("[VR Throw] Thrown lit TNT from {}", hand);
                                    } else {
                                        // Send normal throw packet
                                        ClientNetworkHelper.sendToServer(origin, assistedVel, useBindHeld, playerCrouched, rollDeg, hand);
                                    }
                                } catch (Exception e) {
                                    log.error("Error sending throw packet to server: {}", e.getMessage());
                                    if (hand == InteractionHand.MAIN_HAND) {
                                        resetMain();
                                    } else {
                                        resetOff();
                                    }
                                    return;
                                }

                                // DEBUG
                                if (VRThrowingExtensions.debugMode) {
                                    boolean aimAssistApplied = !assistedVel.equals(launchVel);
                                    player.displayClientMessage(Component.literal(
                                            "[VR Throw] origin=" + origin +
                                                    " relativeVel=" + relativeVel +
                                                    " velLength=" + String.format("%.4f", velLength) +
                                                    " multiplier=" + String.format("%.2f", dynamicMultiplier) +
                                                    " throwerMotion=" + known +
                                                    " relativeMovement=" + String.format("%.3f", relativeMovedDist) +
                                                    " aimAssist=" + aimAssistApplied +
                                                    " useBindHeld=" + useBindHeld +
                                                    " playerCrouched=" + playerCrouched +
                                                    " hand=" + hand), false);
                                }

                                VRAbstraction.haptic(hand, 0.2f);
                            } else {
                                log.debug("[VR Throw] Relative velocity too slow: {}", velLength);
                            }
                        }
                    } else {
                        log.debug("[VR Throw] Insufficient relative movement: {}", relativeMovedDist);
                    }
                }
            } else {
                log.debug("[VR Throw] Released too early. Held {} ticks.", ticksHeld);
            }
            if (hand == InteractionHand.MAIN_HAND) {
                resetMain();
            } else {
                resetOff();
            }
        }
    }

    // Handles catching logic, returns true if catching is active and blocks throwing logic
    private static boolean throwCatching(LocalPlayer player, boolean attackPressed, InteractionHand hand) {
        boolean catchActive = (hand == InteractionHand.MAIN_HAND) ? catchActiveMain : catchActiveOff;
        ThrownProjectileEntity targetProjectile = (hand == InteractionHand.MAIN_HAND) ? targetProjectileMain : targetProjectileOff;
        int catchTicksHeld = (hand == InteractionHand.MAIN_HAND) ? catchTicksHeldMain : catchTicksHeldOff;

        // Check if player's hand slot is empty
        ItemStack activeStack = player.getItemInHand(hand);
        if (!activeStack.isEmpty()) {
            // Player switched to occupied slot, cancel any active catch
            if (catchActive) {
                if (hand == InteractionHand.MAIN_HAND) {
                    cancelCatchMain();
                } else {
                    cancelCatchOff();
                }
                log.debug("[VR Catch] Canceled: Player switched to occupied slot in {}", hand);
            }
            return false;
        }

        Vec3 handPos = VRAbstraction.handPosWorld(hand);
        if (handPos == null) return catchActive;

        // When attack is pressed and not already catching, look for projectiles
        if (!catchActive && attackPressed) {
            // Check if hand is allowed to catch (when both hands target same projectile)
            if (allowedCatchHand != null && allowedCatchHand != hand) {
                log.debug("[VR Catch] Hand {} blocked from catching, {} has priority", hand, allowedCatchHand);
                return false;
            }

            ThrownProjectileEntity nearestProjectile = findNearestProjectile(player, handPos);
            if (nearestProjectile != null) {
                if (hand == InteractionHand.MAIN_HAND) {
                    startCatchMain(nearestProjectile);
                } else {
                    startCatchOff(nearestProjectile);
                }
                log.debug("[VR Catch] Started catching projectile with {}...", hand);
                return true;
            }
        }

        // Continue catch if projectile is found
        else if (catchActive && attackPressed) {
            if (targetProjectile == null || targetProjectile.isRemoved()) {
                if (hand == InteractionHand.MAIN_HAND) {
                    cancelCatchMain();
                } else {
                    cancelCatchOff();
                }
                log.debug("[VR Catch] Canceled: Target projectile no longer exists");
                return false;
            }

            catchTicksHeld++;
            if (hand == InteractionHand.MAIN_HAND) {
                catchTicksHeldMain = catchTicksHeld;
            } else {
                catchTicksHeldOff = catchTicksHeld;
            }
            updateCatchMagnetism(handPos, VRAbstraction.handRotation(hand), hand);

            // Check if projectile is close enough to complete catch
            double distanceToHand = targetProjectile.position().distanceTo(handPos);
            if (distanceToHand <= catchCompletionDistance && catchTicksHeld >= minCatchTicks) {
                if (hand == InteractionHand.MAIN_HAND) {
                    completeCatchMain();
                } else {
                    completeCatchOff();
                }
                log.debug("[VR Catch] Completed catch with {}!", hand);
                return false;
            }
            return true;
        }

        // Released attack button, cancel catch if active
        else if (catchActive) {
            if (hand == InteractionHand.MAIN_HAND) {
                cancelCatchMain();
            } else {
                cancelCatchOff();
            }
            log.debug("[VR Catch] Canceled: Attack button released for {}", hand);
            return false;
        }

        return false;
    }

    // Finds the nearest thrown item within catch range
    private static ThrownProjectileEntity findNearestProjectile(LocalPlayer player, Vec3 handPos) {
        Vec3 min = handPos.subtract(catchMaxDistance, catchMaxDistance, catchMaxDistance);
        Vec3 max = handPos.add(catchMaxDistance, catchMaxDistance, catchMaxDistance);
        AABB searchBox = new AABB(min, max);

        return player.level().getEntitiesOfClass(ThrownProjectileEntity.class, searchBox, entity -> {
                    if (entity.isRemoved()) return false;
                    double distance = entity.position().distanceTo(handPos);
                    return distance <= catchMaxDistance;
                }).stream()
                .min(Comparator.comparingDouble(e -> e.position().distanceTo(handPos)))
                .orElse(null);
    }

    // Finds the nearest thrown item within catch range and return with distance
    private static ProjectileCatchCandidate findNearestProjectileWithDistance(LocalPlayer player, Vec3 handPos) {
        Vec3 min = handPos.subtract(catchMaxDistance, catchMaxDistance, catchMaxDistance);
        Vec3 max = handPos.add(catchMaxDistance, catchMaxDistance, catchMaxDistance);
        AABB searchBox = new AABB(min, max);

        return player.level().getEntitiesOfClass(ThrownProjectileEntity.class, searchBox, entity -> {
                    if (entity.isRemoved()) return false;
                    double distance = entity.position().distanceTo(handPos);
                    return distance <= catchMaxDistance;
                }).stream()
                .map(e -> new ProjectileCatchCandidate(e, e.position().distanceTo(handPos)))
                .min(Comparator.comparingDouble(ProjectileCatchCandidate::distance))
                .orElse(null);
    }

    // Starts catching the target projectile (main hand)
    private static void startCatchMain(ThrownProjectileEntity projectile) {
        catchActiveMain = true;
        targetProjectileMain = projectile;
        catchTicksHeldMain = 0;

        // Send catch packet to server to start magnetism
        ClientNetworkHelper.sendCatchToServer(projectile, true, InteractionHand.MAIN_HAND);
    }

    // Starts catching the target projectile (offhand)
    private static void startCatchOff(ThrownProjectileEntity projectile) {
        catchActiveOff = true;
        targetProjectileOff = projectile;
        catchTicksHeldOff = 0;

        // Send catch packet to server to start magnetism
        ClientNetworkHelper.sendCatchToServer(projectile, true, InteractionHand.OFF_HAND);
    }

    // Updates magnetism effect during catch
    private static void updateCatchMagnetism(Vec3 handPos, Quaternionfc handRotation, InteractionHand hand) {
        ThrownProjectileEntity targetProjectile = (hand == InteractionHand.MAIN_HAND) ? targetProjectileMain : targetProjectileOff;
        if (targetProjectile == null) return;

        Vec3 projectilePos = targetProjectile.position();
        Vec3 toHand = handPos.subtract(projectilePos);
        double distance = toHand.length();

        if (distance > 0.001) {
            // Apply magnetizing effect
            Vec3 magnetEffect = toHand.normalize().scale(catchMagnetStrength);
            Vec3 currentVel = targetProjectile.getDeltaMovement();
            Vec3 newVel = currentVel.scale(0.6).add(magnetEffect); // Blend with current velocity

            // Send updated velocity to server
            ClientNetworkHelper.sendCatchUpdateToServer(targetProjectile, newVel, handRotation);
        }
    }

    // Completes the catch, adding item to player inventory (main hand)
    private static void completeCatchMain() {
        if (targetProjectileMain == null) return;

        // Send completion packet to server
        ClientNetworkHelper.sendCatchCompleteToServer(targetProjectileMain);

        // Reset catch state
        resetCatchMain();

        // Haptic feedback for successful catch
        VRAbstraction.haptic(InteractionHand.MAIN_HAND, 0.5f);
    }

    // Completes the catch, adding item to player inventory (offhand)
    private static void completeCatchOff() {
        if (targetProjectileOff == null) return;

        // Send completion packet to server
        ClientNetworkHelper.sendCatchCompleteToServer(targetProjectileOff);

        // Reset catch state
        resetCatchOff();

        // Haptic feedback for successful catch
        VRAbstraction.haptic(InteractionHand.OFF_HAND, 0.5f);
    }

    // Cancels active catch and releases projectile (main hand)
    private static void cancelCatchMain() {
        if (targetProjectileMain != null) {
            ClientNetworkHelper.sendCatchToServer(targetProjectileMain, false, InteractionHand.MAIN_HAND);
        }
        resetCatchMain();
    }

    // Cancels active catch and releases projectile (offhand)
    private static void cancelCatchOff() {
        if (targetProjectileOff != null) {
            ClientNetworkHelper.sendCatchToServer(targetProjectileOff, false, InteractionHand.OFF_HAND);
        }
        resetCatchOff();
    }

    // Historical hand position for spawn origin offset with player movement
    private static Vec3 historicalHandPosition(LocalPlayer player, InteractionHand hand) {
        Vec3 offset = VRAbstraction.handHistoricalPos(hand, 2, true); // Hand offset from player 2 ticks back
        if (offset != null) return player.position().add(offset);

        // Fallback to current pose if historical data isn't present (that guy joined and threw really fast!)
        return VRAbstraction.handPosWorld(hand);
    }

    // Reset catch state (main hand)
    private static void resetCatchMain() {
        catchActiveMain = false;
        targetProjectileMain = null;
        catchTicksHeldMain = 0;
    }

    // Reset catch state (offhand)
    private static void resetCatchOff() {
        catchActiveOff = false;
        targetProjectileOff = null;
        catchTicksHeldOff = 0;
    }

    // Resets throw variables (main hand)
    private static void resetMain() {
        activeMain = false;
        useBindHeldMain = false;
        playerCrouchedMain = false;
        cancelBreakingMain = false;
        heldItemMain = ItemStack.EMPTY;
        ticksHeldMain = 0;
        tntHelper.stopTracking();
    }

    // Resets throw variables (offhand)
    private static void resetOff() {
        activeOff = false;
        useBindHeldOff = false;
        playerCrouchedOff = false;
        cancelBreakingOff = false;
        heldItemOff = ItemStack.EMPTY;
        ticksHeldOff = 0;
        tntHelper.stopTracking();
    }
}