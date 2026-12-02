package ru.privatenull.pnauth.config.settings;

/** Standalone Paper/Folia restrictions applied while a player is unauthenticated. */
public record PaperSettings(
    boolean teleportEnabled,
    String world,
    double x,
    double y,
    double z,
    float yaw,
    float pitch,
    SuccessDestination successDestination,
    String successWorld,
    double successX,
    double successY,
    double successZ,
    float successYaw,
    float successPitch,
    long successDelayMillis,
    boolean blockMovement,
    boolean blockChat,
    boolean blockCommands,
    boolean blockInteraction,
    boolean blockBreaking,
    boolean blockPlacing,
    boolean blockInventory
) {
    public PaperSettings {
        if (successDelayMillis < 0) {
            throw new IllegalArgumentException("paper.success-teleport.delay-millis must not be negative");
        }
    }

    public enum SuccessDestination {
        ORIGINAL,
        SPAWN,
        CUSTOM,
        NONE
    }
}
