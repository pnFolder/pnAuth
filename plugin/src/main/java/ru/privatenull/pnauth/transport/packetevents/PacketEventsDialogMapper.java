package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.protocol.chat.clickevent.ChangePageClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.ClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.CopyToClipboardClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.CustomClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.OpenUrlClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.RunCommandClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.ShowDialogClickEvent;
import com.github.retrooper.packetevents.protocol.chat.clickevent.SuggestCommandClickEvent;
import com.github.retrooper.packetevents.protocol.dialog.CommonDialogData;
import com.github.retrooper.packetevents.protocol.dialog.ConfirmationDialog;
import com.github.retrooper.packetevents.protocol.dialog.Dialog;
import com.github.retrooper.packetevents.protocol.dialog.DialogListDialog;
import com.github.retrooper.packetevents.protocol.dialog.MultiActionDialog;
import com.github.retrooper.packetevents.protocol.dialog.NoticeDialog;
import com.github.retrooper.packetevents.protocol.dialog.ServerLinksDialog;
import com.github.retrooper.packetevents.protocol.dialog.action.Action;
import com.github.retrooper.packetevents.protocol.dialog.action.DialogTemplate;
import com.github.retrooper.packetevents.protocol.dialog.action.DynamicCustomAction;
import com.github.retrooper.packetevents.protocol.dialog.action.DynamicRunCommandAction;
import com.github.retrooper.packetevents.protocol.dialog.action.StaticAction;
import com.github.retrooper.packetevents.protocol.dialog.body.ItemDialogBody;
import com.github.retrooper.packetevents.protocol.dialog.body.PlainMessage;
import com.github.retrooper.packetevents.protocol.dialog.body.PlainMessageDialogBody;
import com.github.retrooper.packetevents.protocol.dialog.button.ActionButton;
import com.github.retrooper.packetevents.protocol.dialog.button.CommonButtonData;
import com.github.retrooper.packetevents.protocol.dialog.input.BooleanInputControl;
import com.github.retrooper.packetevents.protocol.dialog.input.Input;
import com.github.retrooper.packetevents.protocol.dialog.input.InputControl;
import com.github.retrooper.packetevents.protocol.dialog.input.NumberRangeInputControl;
import com.github.retrooper.packetevents.protocol.dialog.input.SingleOptionInputControl;
import com.github.retrooper.packetevents.protocol.dialog.input.TextInputControl;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.mapper.MappedEntitySet;
import com.github.retrooper.packetevents.protocol.nbt.NBT;
import com.github.retrooper.packetevents.protocol.nbt.NBTByte;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.nbt.NBTDouble;
import com.github.retrooper.packetevents.protocol.nbt.NBTFloat;
import com.github.retrooper.packetevents.protocol.nbt.NBTInt;
import com.github.retrooper.packetevents.protocol.nbt.NBTList;
import com.github.retrooper.packetevents.protocol.nbt.NBTLong;
import com.github.retrooper.packetevents.protocol.nbt.NBTShort;
import com.github.retrooper.packetevents.protocol.nbt.NBTString;
import com.github.retrooper.packetevents.protocol.nbt.NBTType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import ru.privatenull.pnauth.dialog.PlayerDialog;
import ru.privatenull.pnauth.dialog.model.DialogAction;
import ru.privatenull.pnauth.dialog.model.DialogBody;
import ru.privatenull.pnauth.dialog.model.DialogButton;
import ru.privatenull.pnauth.dialog.model.DialogInput;
import ru.privatenull.pnauth.dialog.model.DialogLayout;
import ru.privatenull.pnauth.dialog.model.DialogType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Lossless mapping from pnAuth dialogs to PacketEvents' vanilla protocol model. */
public final class PacketEventsDialogMapper {
    private PacketEventsDialogMapper() {
    }

    public static Dialog map(PlayerDialog source) {
        CommonDialogData common = common(source);
        DialogType type = source.type();
        if (type instanceof DialogType.Notice notice) {
            return new NoticeDialog(common, button(notice.action()));
        }
        if (type instanceof DialogType.Confirmation confirmation) {
            return new ConfirmationDialog(common, button(confirmation.yes()), button(confirmation.no()));
        }
        if (type instanceof DialogType.MultiAction multiAction) {
            return new MultiActionDialog(
                common,
                buttons(multiAction.actions()),
                nullableButton(multiAction.exitAction()),
                multiAction.columns()
            );
        }
        if (type instanceof DialogType.ServerLinks serverLinks) {
            return new ServerLinksDialog(
                common,
                nullableButton(serverLinks.exitAction()),
                serverLinks.columns(),
                serverLinks.buttonWidth()
            );
        }
        if (type instanceof DialogType.DialogList dialogList) {
            MappedEntitySet<Dialog> references;
            if (dialogList.dialogTag() == null) {
                List<Dialog> mapped = new ArrayList<>(dialogList.dialogs().size());
                for (PlayerDialog child : dialogList.dialogs()) {
                    mapped.add(map(child));
                }
                references = new MappedEntitySet<>(mapped);
            } else {
                references = new MappedEntitySet<>(new ResourceLocation(dialogList.dialogTag()));
            }
            return new DialogListDialog(
                common,
                references,
                nullableButton(dialogList.exitAction()),
                dialogList.columns(),
                dialogList.buttonWidth()
            );
        }
        throw new IllegalArgumentException("Unsupported dialog type: " + type);
    }

    private static CommonDialogData common(PlayerDialog source) {
        DialogLayout layout = source.layout();
        return new CommonDialogData(
            layout.title(),
            layout.externalTitle(),
            layout.canCloseWithEscape(),
            layout.pause(),
            com.github.retrooper.packetevents.protocol.dialog.DialogAction.valueOf(layout.afterAction().name()),
            bodies(layout.body()),
            inputs(layout.inputs())
        );
    }

    private static List<com.github.retrooper.packetevents.protocol.dialog.body.DialogBody> bodies(
        List<DialogBody> source
    ) {
        List<com.github.retrooper.packetevents.protocol.dialog.body.DialogBody> result = new ArrayList<>();
        for (DialogBody body : source) {
            if (body instanceof DialogBody.PlainMessage plain) {
                result.add(new PlainMessageDialogBody(new PlainMessage(plain.content(), plain.width())));
            } else if (body instanceof DialogBody.Item item) {
                PlainMessage description = item.description() != null
                    ? new PlainMessage(item.description(), item.descriptionWidth())
                    : null;

                @SuppressWarnings("deprecation")
                ItemStack decodedItem = ItemStack.decode(compound(item.itemStack()), ClientVersion.V_1_21_6);
                result.add(
                    new ItemDialogBody(
                        decodedItem,
                        description,
                        item.showDecorations(),
                        item.showTooltip(),
                        item.width(),
                        item.height()
                    )
                );
            }
        }
        return List.copyOf(result);
    }

    private static List<Input> inputs(List<DialogInput> source) {
        List<Input> result = new ArrayList<>();
        for (DialogInput input : source) {
            InputControl control;
            if (input instanceof DialogInput.Text text) {
                TextInputControl.MultilineOptions multiline = text.multiline() == null
                    ? null
                    : new TextInputControl.MultilineOptions(
                        text.multiline().maximumLines(),
                        text.multiline().height()
                    );
                control = new TextInputControl(
                    text.width(),
                    text.label(),
                    text.labelVisible(),
                    text.initialValue(),
                    text.maximumLength(),
                    multiline
                );
            } else if (input instanceof DialogInput.Toggle toggle) {
                control = new BooleanInputControl(
                    toggle.label(),
                    toggle.initialValue(),
                    Objects.requireNonNull(toggle.onTrue()),
                    Objects.requireNonNull(toggle.onFalse())
                );
            } else if (input instanceof DialogInput.Choice choice) {
                List<SingleOptionInputControl.Entry> options = new ArrayList<>(choice.options().size());
                for (DialogInput.Choice.Option option : choice.options()) {
                    options.add(new SingleOptionInputControl.Entry(option.id(), option.display(), option.initial()));
                }
                control = new SingleOptionInputControl(
                    choice.width(),
                    options,
                    choice.label(),
                    choice.labelVisible()
                );
            } else if (input instanceof DialogInput.NumberRange range) {
                control = new NumberRangeInputControl(
                    range.width(),
                    range.label(),
                    Objects.requireNonNull(range.labelFormat()),
                    new NumberRangeInputControl.RangeInfo(
                        range.start(),
                        range.end(),
                        range.initial(),
                        range.step()
                    )
                );
            } else {
                throw new IllegalArgumentException("Unsupported dialog input: " + input);
            }
            result.add(new Input(input.id(), control));
        }
        return List.copyOf(result);
    }

    private static List<ActionButton> buttons(List<DialogButton> source) {
        List<ActionButton> result = new ArrayList<>(source.size());
        for (DialogButton button : source) {
            result.add(button(button));
        }
        return result;
    }

    private static ActionButton nullableButton(DialogButton source) {
        return source != null ? button(source) : null;
    }

    private static ActionButton button(DialogButton source) {
        return new ActionButton(
            new CommonButtonData(source.label(), source.tooltip(), source.width()),
            action(source.action())
        );
    }

    private static Action action(DialogAction source) {
        if (source == null || source instanceof DialogAction.None) {
            return null;
        }
        if (source instanceof DialogAction.DynamicRunCommand runCommand) {
            return new DynamicRunCommandAction(new DialogTemplate(runCommand.template()));
        }
        if (source instanceof DialogAction.DynamicCustom custom) {
            return new DynamicCustomAction(new ResourceLocation(custom.id()), compound(custom.additions()));
        }
        DialogAction.Static fixed = (DialogAction.Static) source;
        return new StaticAction(click(fixed.type(), fixed.payload()));
    }

    private static ClickEvent click(String rawType, Map<String, Object> payload) {
        String type = rawType.replace("minecraft:", "");
        return switch (type) {
            case "open_url" -> new OpenUrlClickEvent(string(payload, "url"));
            case "run_command" -> new RunCommandClickEvent(string(payload, "command"));
            case "suggest_command" -> new SuggestCommandClickEvent(string(payload, "command"));
            case "change_page" -> new ChangePageClickEvent(number(payload, "page").intValue());
            case "copy_to_clipboard" -> new CopyToClipboardClickEvent(string(payload, "value"));
            case "custom" -> new CustomClickEvent(new ResourceLocation(string(payload, "id")), nbt(payload.get("payload")));
            case "show_dialog" -> new ShowDialogClickEvent(map((PlayerDialog) payload.get("dialog")));
            default -> throw new IllegalArgumentException("Unsupported vanilla dialog action: " + rawType);
        };
    }

    private static NBTCompound compound(Map<String, Object> values) {
        NBTCompound result = new NBTCompound();
        values.forEach((key, value) -> result.setTag(key, nbt(value)));
        return result;
    }

    private static NBT nbt(Object value) {
        if (value == null) {
            return new NBTCompound();
        }
        if (value instanceof NBT tag) {
            return tag;
        }
        if (value instanceof Map<?, ?> map) {
            NBTCompound result = new NBTCompound();
            map.forEach((key, child) -> result.setTag(String.valueOf(key), nbt(child)));
            return result;
        }
        if (value instanceof List<?> list) {
            List<NBT> values = new ArrayList<>(list.size());
            for (Object element : list) {
                values.add(nbt(element));
            }
            @SuppressWarnings("unchecked")
            NBTType<NBT> commonType = (NBTType<NBT>) NBTList.getCommonTagType(values);
            return new NBTList<>(commonType, values);
        }
        if (value instanceof Boolean b) {
            return new NBTByte(b ? (byte) 1 : (byte) 0);
        }
        if (value instanceof Byte b) {
            return new NBTByte(b);
        }
        if (value instanceof Short s) {
            return new NBTShort(s);
        }
        if (value instanceof Integer i) {
            return new NBTInt(i);
        }
        if (value instanceof Long l) {
            return new NBTLong(l);
        }
        if (value instanceof Float f) {
            return new NBTFloat(f);
        }
        if (value instanceof Double d) {
            return new NBTDouble(d);
        }
        return new NBTString(value.toString());
    }

    private static String string(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing action field: " + key);
        }
        return value.toString();
    }

    private static Number number(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number n) {
            return n;
        }
        throw new IllegalArgumentException("Action field is not numeric: " + key);
    }
}
