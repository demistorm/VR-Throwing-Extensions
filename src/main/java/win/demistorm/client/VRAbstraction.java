package win.demistorm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.client.Tracker;
import org.vivecraft.api.client.VRClientAPI;
import org.vivecraft.api.data.VRBodyPart;
import org.vivecraft.api.data.VRBodyPartData;
import org.vivecraft.api.data.VRPose;
import org.vivecraft.api.data.VRPoseHistory;

// Router over VR backends
public final class VRAbstraction {

    private VRAbstraction() {}

    public static boolean isVRAvailable() {
        return VivecraftGate.isVivecraftPresent();
    }

    public static boolean isVRActive() {
        return VivecraftGate.isVivecraftPresent() && VivecraftImpl.isVRActive();
    }

    public static void registerThrowTracker() {
        if (VivecraftGate.isVivecraftPresent()) {
            VivecraftImpl.registerThrowTracker();
        }
    }

    public static boolean isVRPlayer(LocalPlayer player) {
        return player != null && VivecraftGate.isVivecraftPresent() && VivecraftImpl.isVRPlayer(player);
    }

    // Pre-tick world position of player hand
    public static Vec3 handPosWorld(InteractionHand hand) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.handPosWorld(hand);
        }
        return null;
    }

    // World position of hand with arg for n ticks back
    public static Vec3 handPosWorld(InteractionHand hand, int ticksBack) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.handPosWorld(hand, ticksBack);
        }
        return null;
    }

    // Hand rotation in world space
    public static Quaternionfc handRotation(InteractionHand hand) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.handRotation(hand);
        }
        return null;
    }

    // Net hand movement relative to player over the last n ticks
    public static Vec3 relativeNetMovement(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.relativeNetMovement(hand, ticks);
        }
        return null;
    }

    // Average hand velocity relative to player over the last n ticks
    public static Vec3 relativeVelocity(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.relativeVelocity(hand, ticks);
        }
        return null;
    }

    // Average hand speed relative to player over the last n ticks
    public static double relativeSpeed(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) {
            return VivecraftImpl.relativeSpeed(hand, ticks);
        }
        return 0.0;
    }

    public static void haptic(InteractionHand hand, float seconds) {
        if (VivecraftGate.isVivecraftPresent()) {
            VivecraftImpl.haptic(hand, seconds);
        }
    }

    // Only loaded when Vivecraft is around
    private static final class VivecraftImpl {

        static boolean isVRActive() {
            return VRClientAPI.instance().isVRActive();
        }

        static void registerThrowTracker() {
            VRClientAPI.instance().addClientRegistrationHandler(event ->
                    event.registerTrackers(new ThrowTracker()));
        }

        static boolean isVRPlayer(LocalPlayer player) {
            return VRAPI.instance().isVRPlayer(player);
        }

        static Vec3 handPosWorld(InteractionHand hand) {
            VRPose pose = VRClientAPI.instance().getPreTickWorldPose();
            if (pose == null) return null;
            VRBodyPartData handData = pose.getHand(hand);
            return handData == null ? null : handData.getPos();
        }

        static Quaternionfc handRotation(InteractionHand hand) {
            VRPose pose = VRClientAPI.instance().getPreTickWorldPose();
            if (pose == null) return null;
            VRBodyPartData handData = pose.getHand(hand);
            return handData == null ? null : handData.getRotation();
        }

        static Vec3 handPosWorld(InteractionHand hand, int ticksBack) {
            VRPoseHistory hist = history();
            if (hist == null) return null;
            try {
                VRPose pose = hist.getHistoricalData(ticksBack);
                if (pose == null) return null;
                VRBodyPartData handData = pose.getHand(hand);
                return handData == null ? null : handData.getPos();
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        static Vec3 relativeNetMovement(InteractionHand hand, int ticks) {
            VRPoseHistory hist = history();
            if (hist == null) return null;
            return hist.netMovement(bodyPart(hand), ticks, true);
        }

        static Vec3 relativeVelocity(InteractionHand hand, int ticks) {
            VRPoseHistory hist = history();
            if (hist == null) return null;
            return hist.averageVelocity(bodyPart(hand), ticks, true);
        }

        static double relativeSpeed(InteractionHand hand, int ticks) {
            VRPoseHistory hist = history();
            if (hist == null) return 0.0;
            return hist.averageSpeed(bodyPart(hand), ticks, true);
        }

        static void haptic(InteractionHand hand, float seconds) {
            VRClientAPI.instance().triggerHapticPulse(VRBodyPart.fromInteractionHand(hand), seconds);
        }

        private static VRPoseHistory history() {
            LocalPlayer player = Minecraft.getInstance().player;
            return player == null ? null : VRAPI.instance().getHistoricalVRPoses(player);
        }

        private static VRBodyPart bodyPart(InteractionHand hand) {
            return hand == InteractionHand.MAIN_HAND ? VRBodyPart.MAIN_HAND : VRBodyPart.OFF_HAND;
        }

        // ThrowHelper tick loop
        static final class ThrowTracker implements Tracker {
            @Override
            public ProcessType processType() {
                return ProcessType.PER_TICK;
            }

            @Override
            public boolean isActive(LocalPlayer player) {
                return player != null && VRAPI.instance().isVRPlayer(player);
            }

            @Override
            public void activeProcess(LocalPlayer player) {
                ThrowHelper.processTick(player);
            }

            @Override
            public void inactiveProcess(LocalPlayer player) {
                ThrowHelper.processTickInactive();
            }
        }
    }
}
