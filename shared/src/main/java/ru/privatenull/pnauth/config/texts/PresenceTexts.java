package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Тексты /auth presence и /auth release: кто какой ник держит и как снять отметку вручную. */
public final class PresenceTexts {
    /** Английский вместо русского, объявленного в полях. */
    void english() {
        USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth presence [player] | "
            + "/pnauth release <player></color>");
        DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>One account per proxy is off "
            + "(network.cluster.single-session).</color>");
        MINE = Message.of("  <color:#9EFC65>✔</color>  <color:#FFFFFF>Nicks held by this proxy: {count}. Mark lifetime "
            + "{lifetime} s.</color>");
        ROW = Message.of("    <color:#A7F3D0>{target}</color> <color:#69747E>playing for {seconds} s</color>");
        NONE_HERE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>This proxy holds no nicks.</color>");
        HOLDER = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> is held by "
            + "{holder}.</color>");
        FREE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> is free.</color>");
        RELEASED = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> released, "
            + "it was held by {holder}. If the player is still online on a live proxy, that proxy takes the nick again "
            + "on its next refresh.</color>");
        NOT_HELD = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> is not held, "
            + "nothing to release.</color>");
        UNAVAILABLE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>The shared storage does not answer. "
            + "Try again in a moment.</color>");
    }

    public Message USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth presence [игрок] | "
        + "/pnauth release <игрок></color>");
    public Message DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>«Один аккаунт — один прокси» "
        + "выключено (network.cluster.single-session).</color>");
    public Message MINE = Message.of("  <color:#9EFC65>✔</color>  <color:#FFFFFF>Ников на этом прокси: {count}. Срок "
        + "отметки {lifetime} с.</color>");
    public Message ROW = Message.of("    <color:#A7F3D0>{target}</color> <color:#69747E>играет {seconds} с</color>");
    public Message NONE_HERE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>На этом прокси ников нет.</color>");
    public Message HOLDER = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> "
        + "держит {holder}.</color>");
    public Message FREE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> "
        + "свободен.</color>");
    public Message RELEASED = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> "
        + "освобождён, его держал {holder}. Если игрок ещё в игре на живом прокси, тот займёт ник снова при ближайшем "
        + "обновлении.</color>");
    public Message NOT_HELD = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{target}</color><color:#FFFFFF> "
        + "никем не занят, снимать нечего.</color>");
    public Message UNAVAILABLE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Общее хранилище не отвечает. "
        + "Повторите позже.</color>");
}
