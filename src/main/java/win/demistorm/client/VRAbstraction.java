package win.demistorm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;
import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.visor.api.VisorClient;
import org.vmstudio.visor.api.client.player.VRLocalPlayer;
import org.vmstudio.visor.api.common.HandType;
import org.vmstudio.visor.api.common.player.VRPlayerPose;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.client.Tracker;
import org.vivecraft.api.client.VRClientAPI;
import org.vivecraft.api.data.VRBodyPart;
import org.vivecraft.api.data.VRBodyPartData;
import org.vivecraft.api.data.VRPose;
import org.vivecraft.api.data.VRPoseHistory;
import win.demistorm.client.visor.VteVisorAddon;

import java.util.ArrayList;
import java.util.List;

// Router over VR backends
public final class VRAbstraction {

    private VRAbstraction() {}

    public static boolean isVRAvailable() {
        return VivecraftGate.isVivecraftPresent() || VisorGate.isVisorPresent();
    }

    // Reports active backend name
    public static String backendName() {
        if (VivecraftGate.isVivecraftPresent()) return "Vivecraft";
        if (VisorGate.isVisorPresent()) return "Visor";
        return null;
    }

    public static boolean isVRActive() {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.isVRActive();
        if (VisorGate.isVisorPresent()) return VisorImpl.isVRActive();
        return false;
    }

    public static void registerThrowTracker() {
        if (VivecraftGate.isVivecraftPresent()) {
            VivecraftImpl.registerThrowTracker();
        } else if (VisorGate.isVisorPresent()) {
            VisorImpl.registerThrowTracker();
        }
    }

    public static boolean isVRPlayer(LocalPlayer player) {
        if (player == null) return false;
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.isVRPlayer(player);
        if (VisorGate.isVisorPresent()) return VisorImpl.isVRPlayer(player);
        return false;
    }

    // Pre-tick world position of player hand
    public static Vec3 handPosWorld(InteractionHand hand) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.handPosWorld(hand);
        if (VisorGate.isVisorPresent()) return VisorImpl.handPosWorld(hand);
        return null;
    }

    // Hand position n ticks back (relative to player when true)
    public static Vec3 handHistoricalPos(InteractionHand hand, int ticksBack, boolean relative) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.handHistoricalPos(hand, ticksBack, relative);
        if (VisorGate.isVisorPresent()) return VisorImpl.handHistoricalPos(hand, ticksBack, relative);
        return null;
    }

    // Hand rotation in world space
    public static Quaternionfc handRotation(InteractionHand hand) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.handRotation(hand);
        if (VisorGate.isVisorPresent()) return VisorImpl.handRotation(hand);
        return null;
    }

    // Net hand movement relative to player over the last n ticks
    public static Vec3 relativeNetMovement(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.relativeNetMovement(hand, ticks);
        if (VisorGate.isVisorPresent()) return VisorImpl.relativeNetMovement(hand, ticks);
        return null;
    }

    // Average hand velocity relative to player over the last n ticks
    public static Vec3 relativeVelocity(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.relativeVelocity(hand, ticks);
        if (VisorGate.isVisorPresent()) return VisorImpl.relativeVelocity(hand, ticks);
        return null;
    }

    // Average hand speed relative to player over the last n ticks
    public static double relativeSpeed(InteractionHand hand, int ticks) {
        if (VivecraftGate.isVivecraftPresent()) return VivecraftImpl.relativeSpeed(hand, ticks);
        if (VisorGate.isVisorPresent()) return VisorImpl.relativeSpeed(hand, ticks);
        return 0.0;
    }

    public static void haptic(InteractionHand hand, float seconds) {
        if (VivecraftGate.isVivecraftPresent()) {
            VivecraftImpl.haptic(hand, seconds);
        } else if (VisorGate.isVisorPresent()) {
            VisorImpl.haptic(hand, seconds);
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

        static Vec3 handHistoricalPos(InteractionHand hand, int ticksBack, boolean relative) {
            VRPoseHistory hist = history();
            if (hist == null) return null;
            try {
                VRPose pose = hist.getHistoricalData(ticksBack, relative);
                if (pose == null) return null;
                VRBodyPartData handData = pose.getHand(hand);
                return handData == null ? null : handData.getPos();
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        static Quaternionfc handRotation(InteractionHand hand) {
            VRPose pose = VRClientAPI.instance().getPreTickWorldPose();
            if (pose == null) return null;
            VRBodyPartData handData = pose.getHand(hand);
            return handData == null ? null : handData.getRotation();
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

    // Only loaded when Visor is around
    private static final class VisorImpl {

        static boolean isVRActive() {
            return VisorAPI.clientState().stateMode().isActive();
        }

        static void registerThrowTracker() {
            VisorAPI.registerAddon(new VteVisorAddon());
        }

        static boolean isVRPlayer(LocalPlayer player) {
            return VisorAPI.getVRPlayer(player) != null;
        }

        static Vec3 handPosWorld(InteractionHand hand) {
            VRLocalPlayer vrPlayer = localPlayer();
            if (vrPlayer == null) return null;
            return vrPlayer.getPoseDataPrevious().getHand(HandType.fromMc(hand)).getPositionVec3();
        }

        static Vec3 handHistoricalPos(InteractionHand hand, int ticksBack, boolean relative) {
            VRLocalPlayer vrPlayer = localPlayer();
            if (vrPlayer == null) return null;
            VRPlayerPose pose = vrPlayer.getPoseHistoryTick().getEntry(ticksBack);
            if (pose == null) return null;
            if (relative) {
                // Shift offset onto player (Visor measures relative from the room anchor instead of from feet like Vivecraft)
                LocalPlayer player = vrPlayer.getMcPlayer();
                if (player == null) return null;
                Vector3fc origin = vrPlayer.getPoseData().getOrigin();
                Vector3fc rel = pose.getHand(HandType.fromMc(hand)).getRelativePosition();
                return new Vec3(rel.x() + origin.x() - player.getX(),
                        rel.y() + origin.y() - player.getY(),
                        rel.z() + origin.z() - player.getZ());
            }
            return pose.getHand(HandType.fromMc(hand)).getPositionVec3();
        }

        static Quaternionfc handRotation(InteractionHand hand) {
            VRLocalPlayer vrPlayer = localPlayer();
            if (vrPlayer == null) return null;
            return new Quaternionf().setFromNormalized(
                    vrPlayer.getPoseDataPrevious().getHand(HandType.fromMc(hand)).getRotation());
        }

        static Vec3 relativeNetMovement(InteractionHand hand, int ticks) {
            List<Vector3fc> positions = relativePositions(hand, ticks);
            if (positions == null || positions.size() <= 1) return Vec3.ZERO;
            Vector3fc newest = positions.get(0);
            Vector3fc oldest = positions.get(positions.size() - 1);
            return new Vec3(newest.x() - oldest.x(), newest.y() - oldest.y(), newest.z() - oldest.z());
        }

        static Vec3 relativeVelocity(InteractionHand hand, int ticks) {
            List<Vector3fc> positions = relativePositions(hand, ticks);
            if (positions == null || positions.size() <= 1) return Vec3.ZERO;
            Vector3fc newest = positions.get(0);
            Vector3fc oldest = positions.get(positions.size() - 1);
            int window = positions.size() - 1;
            return new Vec3(
                    (newest.x() - oldest.x()) / window,
                    (newest.y() - oldest.y()) / window,
                    (newest.z() - oldest.z()) / window);
        }

        static double relativeSpeed(InteractionHand hand, int ticks) {
            List<Vector3fc> positions = relativePositions(hand, ticks);
            if (positions == null || positions.size() <= 1) return 0.0;
            double total = 0;
            for (int i = 0; i < positions.size() - 1; i++) {
                total += positions.get(i).distance(positions.get(i + 1));
            }
            return total / (positions.size() - 1);
        }

        static void haptic(InteractionHand hand, float seconds) {
            VisorClient client = VisorAPI.client();
            if (client == null) return;
            client.getInputManager().triggerHapticPulse(HandType.fromMc(hand), seconds);
        }

        private static VRLocalPlayer localPlayer() {
            VisorClient client = VisorAPI.client();
            return client == null ? null : client.getVRLocalPlayer();
        }

        // Hand positions relative to player
        private static List<Vector3fc> relativePositions(InteractionHand hand, int ticks) {
            VRLocalPlayer vrPlayer = localPlayer();
            if (vrPlayer == null) return null;
            org.vmstudio.visor.api.common.player.VRPoseHistory history = vrPlayer.getPoseHistoryTick();
            List<Vector3fc> positions = new ArrayList<>(ticks + 1);
            for (int i = 0; i <= ticks; i++) {
                VRPlayerPose pose = history.getEntry(i);
                if (pose == null) break;
                positions.add(pose.getHand(HandType.fromMc(hand)).getRelativePosition());
            }
            return positions;
        }
    }
}
