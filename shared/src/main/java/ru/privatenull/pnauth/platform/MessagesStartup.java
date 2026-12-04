package ru.privatenull.pnauth.platform;

import java.util.HashMap;
import java.util.Map;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.ViewPreferences;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.message.Messages;

/** Тексты игрокам: сборка и подключение к сервисам. */
final class MessagesStartup {
    private MessagesStartup() {
    }

    static AuthMessages create(AuthConfig config, AuthEnvironment environment, AuthService authService) {
        // Тексты лежат в секциях texts файлов настроек, рядом со своими настройками.
        AuthMessages messages = AuthMessagesYamlConfig.compose(
            config.locale(), config.texts(), config.messageFormat());
        messages.views(new ViewPreferences(authService.sharedData()));
        messages.formats(config.formats());
        messages.cardValues(Map.of(
            "timeout", Long.toString(config.features().authTimeout().toSeconds()),
            "register_timeout", Long.toString(config.features().authTimeout(true).toSeconds()),
            "min", Integer.toString(config.security().minPasswordLength()),
            "max", Integer.toString(config.security().maxPasswordLength())));
        // Действия из texts (звук, титул, команда) выполняет pnLibrary.
        messages.effectRunner((playerId, actions, values) -> {
            Audiences audiences = environment.getAudiences();
            OnlinePlayer player = audiences != null ? audiences.player(playerId) : null;
            if (player != null && environment.module() != null) {
                environment.module().getActions().context(player, player, new HashMap<String, Object>(values))
                    .execute(actions);
            }
        });
        messages.passwordInChat(config.commands().passwordInChat());
        messages.steps().repeatPassword(config.features().repeatPasswordWhenRegister());
        authService.installMessages(messages);
        Messages.use(messages);
        return messages;
    }
}
