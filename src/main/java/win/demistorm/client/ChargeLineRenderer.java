package win.demistorm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;
import win.demistorm.VRThrowingExtensions;
import win.demistorm.client.config.ClientOnlyConfig;

//? if <=1.21.1
//import com.mojang.blaze3d.vertex.PoseStack;

// Dynamic charge meter for flatscreen throws
public class ChargeLineRenderer {

    // Tunables
    private static final float maxLineLengthPx = 80.0f;      // Maximum trail length at full power
    private static final float trailPxPerDeg   = 1.5f;       // Trail scale, screen degrees into pixels
    private static final float trailSagPx      = 4.0f;       // Sag toward the tail end
    private static final int   segmentCount    = 16;         // Draw resolution
    private static final float baseRadiusPx    = 2.5f;       // Bead radius at the crosshair
    private static final float tipRadiusPx     = 1.2f;       // Bead radius at the tail end
    private static final int chargedColor = 0x99FFFFFF;      // White at 60%
    private static final int weakColor = 0x73C8C8C8;         // Gray while a release would cancel
    private static final float minMotionDeg    = 0.6f;       // Windowed screen degrees before anything draws
    private static final float powerSmoothRate = 12.0f;      // Per second smoothing of the displayed power

    // Per frame camera samples
    private static final int SAMPLE_CAP = 128;
    private static final long[] sampleTime = new long[SAMPLE_CAP];
    private static final float[] sampleYaw = new float[SAMPLE_CAP];
    private static final float[] samplePitch = new float[SAMPLE_CAP];
    private static int sampleHead = 0;
    private static int sampleCount = 0;

    // Scratch for the traced curve (degrees then pixels)
    private static final float[] xs = new float[SAMPLE_CAP + 1];
    private static final float[] ys = new float[SAMPLE_CAP + 1];
    private static final float[] rxs = new float[segmentCount + 1];
    private static final float[] rys = new float[segmentCount + 1];
    private static int pointCount = 0;

    // Display state
    private static boolean chargingLast = false;
    private static boolean armedLast = false;
    private static double smoothedPower = 0.0;
    private static long lastFrameNanos = 0L;
    private static long lastDebugNanos = 0L;

    // HUD entry called by ChargeLineMixin
    public static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        long now = System.nanoTime();
        float frameDt = lastFrameNanos == 0L ? 0.0f : Math.min((now - lastFrameNanos) * 1.0e-9f, 0.1f);
        lastFrameNanos = now;

        if (!VRAbstraction.isVRActive()) recordSample(player, now);

        if (!ClientOnlyConfig.ACTIVE.showPancakeCharge) return;

        // Regular drops don't show line
        boolean charging = PancakeHandler.isCharging()
                && PancakeHandler.chargeTicks() >= PancakeHandler.holdThresholdTicks;
        if (!charging) {
            chargingLast = false;
            armedLast = false;
            smoothedPower = 0.0;
            return;
        }
        if (!chargingLast) {
            chargingLast = true;
            smoothedPower = PancakeHandler.previewPower();
        }

        double target = PancakeHandler.previewPower();
        double ease = 1.0 - Math.exp(-powerSmoothRate * frameDt);
        smoothedPower += (target - smoothedPower) * ease;

        // Trace the same lookback window the throw power uses
        long windowNanos = PancakeHandler.maxCameraLookbackTicks * 50_000_000L + 20_000_000L;
        buildCurve(now - windowNanos);
        if (pointCount < 2) return;

        float motionDeg = pathLength(xs, ys, pointCount);
        if (motionDeg < minMotionDeg) return;

        resample();

        float thresholdPower = (float) PancakeHandler.powerForCursorSpeed(PancakeHandler.weakCursorSpeed);
        boolean armed = PancakeHandler.previewWouldThrow()
                || (armedLast && PancakeHandler.previewPower() >= thresholdPower * 0.8f);
        armedLast = armed;
        int argb = armed ? chargedColor : weakColor;

        float tx = rxs[segmentCount];
        float ty = rys[segmentCount];
        for (int i = 0; i <= segmentCount; i++) {
            rxs[i] = (rxs[i] - tx) * trailPxPerDeg;
            rys[i] = (ty - rys[i]) * trailPxPerDeg;
        }

        float clipPx = (float) (Math.sqrt(smoothedPower / PancakeHandler.maxThrowSpeed) * maxLineLengthPx);
        int tailIndex = segmentCount;
        float walked = 0.0f;
        boolean clipped = false;
        while (tailIndex > 0) {
            float dx = rxs[tailIndex - 1] - rxs[tailIndex];
            float dy = rys[tailIndex - 1] - rys[tailIndex];
            float segLen = (float) Math.sqrt(dx * dx + dy * dy);
            if (walked + segLen >= clipPx) {
                float frac = segLen < 1.0e-5f ? 0.0f : (clipPx - walked) / segLen;
                rxs[tailIndex - 1] = rxs[tailIndex] + dx * frac;
                rys[tailIndex - 1] = rys[tailIndex] + dy * frac;
                clipped = true;
                break;
            }
            walked += segLen;
            tailIndex--;
        }
        int first = clipped ? tailIndex - 1 : 0;

        float ax = (graphics.guiWidth() - 15) / 2 + 7.5f;
        float ay = (graphics.guiHeight() - 15) / 2 + 7.5f;

        if (VRThrowingExtensions.debugMode) {
            debugTelemetry(now, armed, motionDeg, walked, clipPx);
        }

        for (int i = first; i <= segmentCount; i++) {
            float t = (segmentCount - i) / (float) segmentCount;
            if (!armed) rys[i] += trailSagPx * t * t; // Sag toward the tail end
            rxs[i] += ax;
            rys[i] += ay;
        }

        float totalLen = 0.0f;
        for (int i = first; i < segmentCount; i++) {
            float dx = rxs[i + 1] - rxs[i];
            float dy = rys[i + 1] - rys[i];
            totalLen += (float) Math.sqrt(dx * dx + dy * dy);
        }
        if (totalLen < 0.5f) return;
        float pos = totalLen;
        int si = segmentCount;
        float siEnd = totalLen;
        while (pos > 0.0f) {
            while (si > first) {
                float dx = rxs[si] - rxs[si - 1];
                float dy = rys[si] - rys[si - 1];
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (siEnd - len <= pos) break;
                siEnd -= len;
                si--;
            }
            float bx = rxs[si];
            float by = rys[si];
            if (si > first) {
                float dx = rxs[si] - rxs[si - 1];
                float dy = rys[si] - rys[si - 1];
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len > 1.0e-6f) {
                    float t = Math.min(Math.max((siEnd - pos) / len, 0.0f), 1.0f);
                    bx = rxs[si] - dx * t;
                    by = rys[si] - dy * t;
                }
            }
            float u = (totalLen - pos) / totalLen;
            float radius = baseRadiusPx - (baseRadiusPx - tipRadiusPx) * u;
            stampCircle(graphics, bx, by, radius, argb);
            pos -= 2.0f * radius;
        }
    }

    // DEBUG
    private static void debugTelemetry(long now, boolean armed, float motionDeg, float trailPx, float clipPx) {
        if (now - lastDebugNanos < 500_000_000L) return;
        lastDebugNanos = now;
        VRThrowingExtensions.log.info("[ChargeLine] ticks={} power={} armed={} motion={} trail={} clip={}",
                PancakeHandler.chargeTicks(),
                String.format("%.2f", PancakeHandler.previewPower()),
                armed,
                String.format("%.1f", motionDeg),
                String.format("%.1f", trailPx),
                String.format("%.1f", clipPx));
    }

    private static void stampCircle(GuiGraphics graphics, float x, float y, float radius, int argb) {
        //? if <=1.21.1 {
        /*PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0f);
        pose.scale(0.5f, 0.5f, 1.0f);
        stampRows(graphics, radius * 2.0f, argb);
        pose.popPose();
        *///?} else {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.5f, 0.5f);
        stampRows(graphics, radius * 2.0f, argb);
        pose.popMatrix();
        //?}
    }

    private static void stampRows(GuiGraphics graphics, float r, int argb) {
        int rows = Math.max(2, Math.round(r));
        for (int j = -rows; j < rows; j++) {
            float c = j + 0.5f;
            float w = (float) Math.sqrt(Math.max(0.0f, r * r - c * c));
            if (w < 0.5f) continue;
            graphics.fill(-Math.round(w), j, Math.round(w), j + 1, argb);
        }
    }

    // One sample per rendered frame
    private static void recordSample(LocalPlayer player, long now) {
        sampleTime[sampleHead] = now;
        sampleYaw[sampleHead] = player.getYRot();
        samplePitch[sampleHead] = player.getXRot();
        sampleHead = (sampleHead + 1) % SAMPLE_CAP;
        if (sampleCount < SAMPLE_CAP) sampleCount++;
    }

    // Integrates the windowed camera motion into a screen space polyline
    private static void buildCurve(long cutoff) {
        pointCount = 0;
        if (sampleCount < 2) return;

        int newest = (sampleHead - 1 + SAMPLE_CAP) % SAMPLE_CAP;
        int oldest = sampleCount < SAMPLE_CAP ? 0 : sampleHead;

        while (oldest != newest && sampleTime[oldest] < cutoff) {
            oldest = (oldest + 1) % SAMPLE_CAP;
        }
        if (oldest == newest) return;

        xs[0] = 0.0f;
        ys[0] = 0.0f;
        pointCount = 1;

        float px = 0.0f;
        float py = 0.0f;
        int idx = oldest;
        while (idx != newest) {
            int next = (idx + 1) % SAMPLE_CAP;
            float dyaw = Mth.wrapDegrees(sampleYaw[next] - sampleYaw[idx]);
            float dpitch = samplePitch[next] - samplePitch[idx];
            px += dyaw;
            py -= dpitch;
            xs[pointCount] = px;
            ys[pointCount] = py;
            pointCount++;
            idx = next;
        }
    }

    private static float pathLength(float[] px, float[] py, int count) {
        float total = 0.0f;
        for (int i = 1; i < count; i++) {
            float dx = px[i] - px[i - 1];
            float dy = py[i] - py[i - 1];
            total += (float) Math.sqrt(dx * dx + dy * dy);
        }
        return total;
    }

    private static void resample() {
        float total = pathLength(xs, ys, pointCount);
        float step = total / segmentCount;
        rxs[0] = xs[0];
        rys[0] = ys[0];
        int out = 1;
        float nextAt = step;
        float walked = 0.0f;
        for (int i = 1; i < pointCount && out <= segmentCount; i++) {
            float dx = xs[i] - xs[i - 1];
            float dy = ys[i] - ys[i - 1];
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            float segEnd = walked + len;
            while (out <= segmentCount && nextAt <= segEnd + 1.0e-4f) {
                float t = len < 1.0e-6f ? 0.0f : (nextAt - walked) / len;
                if (t < 0.0f) t = 0.0f;
                if (t > 1.0f) t = 1.0f;
                rxs[out] = xs[i - 1] + dx * t;
                rys[out] = ys[i - 1] + dy * t;
                out++;
                nextAt += step;
            }
            walked = segEnd;
        }
        for (int i = out; i <= segmentCount; i++) {
            rxs[i] = xs[pointCount - 1];
            rys[i] = ys[pointCount - 1];
        }
        rxs[segmentCount] = xs[pointCount - 1];
        rys[segmentCount] = ys[pointCount - 1];
    }
}
