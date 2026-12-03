package win.demistorm.client.visor;

import net.minecraft.client.player.LocalPlayer;
import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.visor.api.client.tasks.TaskType;
import org.vmstudio.visor.api.client.tasks.VisorTask;
import org.vmstudio.visor.api.common.addon.VisorAddon;
import win.demistorm.client.ThrowHelper;

// ThrowHelper tick loop via Visor
public class VisorThrowTask extends VisorTask {

    private static final String TASK_ID = "vte_throw";

    public VisorThrowTask(VisorAddon owner) {
        super(owner);
    }

    @Override
    public String getId() {
        return TASK_ID;
    }

    @Override
    public TaskType getType() {
        return TaskType.VR_PLAYER_TICK;
    }

    @Override
    public boolean isActive(LocalPlayer player) {
        return player != null && VisorAPI.getVRPlayer(player) != null;
    }

    @Override
    protected void onRun(LocalPlayer player) {
        ThrowHelper.processTick(player);
    }

    @Override
    protected void onClear(LocalPlayer player) {
        ThrowHelper.processTickInactive();
    }
}
