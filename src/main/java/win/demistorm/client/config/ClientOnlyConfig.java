package win.demistorm.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import win.demistorm.VRThrowingExtensions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// Client-only settings (blood effects, etc.)
public final class ClientOnlyConfig {

    public static final class Data {
        public boolean throwingEnabled = true; // Throwing on by default
        public boolean bloodEffect = true; // Blood particles on by default
        public boolean showPancakeCharge = true; // Charge line on by default
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIGDIR = Path.of("config/vr-throwing-extensions");
    private static final Path FILE = CONFIGDIR.resolve("vr_throwing_extensions-client.json");

    public static final Data ACTIVE = new Data();

    public static void loadOrCreate() {
        Data d = read();
        write(d);
        ACTIVE.throwingEnabled = d.throwingEnabled;
        ACTIVE.bloodEffect = d.bloodEffect;
        ACTIVE.showPancakeCharge = d.showPancakeCharge;
        VRThrowingExtensions.log.info("[Config] Throwing setting loaded: {}", ACTIVE.throwingEnabled ? "ENABLED" : "DISABLED");
        VRThrowingExtensions.log.info("[Config] Blood effect setting loaded: {}", ACTIVE.bloodEffect ? "ENABLED" : "DISABLED");
    }

    private static Data read() {
        try {
            if (Files.exists(FILE))
                return GSON.fromJson(Files.readString(FILE), Data.class);
        } catch (IOException ignored) {}
        return new Data();
    }

    public static void write(Data d) {
        try {
            Files.createDirectories(CONFIGDIR);
            Files.writeString(FILE, GSON.toJson(d));
        } catch (IOException e) {
            VRThrowingExtensions.log.error("Unable to write client-only config!", e);
        }
    }

    private ClientOnlyConfig() {}
}