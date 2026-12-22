package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Group;
import com.socialpath.desktop.model.Option;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Creating a group, or changing one. */
final class GroupFormPage extends VBox {

    private static final String OWN_TOPIC = "OTHER";

    private final FormMessage message = new FormMessage();
    private final TextField name = new TextField();
    private final OptionBox topic;
    private final TextField ownTopic = Ui.field("e.g. Urban gardening");
    private final TextArea description = new TextArea();
    private final TextField website = Ui.field("https://");

    private record Loaded(Group group, List<Option> topics) {
    }

    static Page create(Session session, Navigator navigator) {
        return Page.of(session, () -> session.reference().reference(), reference -> {
            GroupFormPage form = new GroupFormPage(reference.groupCategories());
            form.build("Create a group", "You will be its owner and can add admins later.", null, "Create",
                    () -> form.send(session, () -> session.groups().create(form.values()), navigator));
            return form;
        });
    }

    static Page edit(Session session, Navigator navigator, long groupId) {
        return Page.of(session, () -> new Loaded(session.groups().group(groupId),
                session.reference().reference().groupCategories()), loaded -> edit(session, navigator, loaded));
    }

    private static Node edit(Session session, Navigator navigator, Loaded loaded) {
        Group group = loaded.group();
        GroupFormPage form = new GroupFormPage(loaded.topics());
        form.fill(group);
        AvatarPicker avatar = new AvatarPicker(group.imageId(), session.images());
        form.build("About the group", null, avatar, "Save", () -> {
            Map<String, String> values = form.values();
            values.put("removeImage", String.valueOf(avatar.isRemoved()));
            form.send(session, () -> session.groups().update(group.id(), values, avatar.chosen()), navigator);
        });
        return form;
    }

    private GroupFormPage(List<Option> topics) {
        topic = new OptionBox("No topic", topics);
        getStyleClass().add("form-card");
        setMaxWidth(500);
        setMaxHeight(USE_PREF_SIZE);
    }

    private void fill(Group group) {
        name.setText(group.name());
        topic.select(group.category());
        ownTopic.setText(group.customCategory());
        description.setText(group.description());
        website.setText(group.website());
    }

    private void build(String title, String subtitle, Node avatar, String action, Runnable onAction) {
        getChildren().add(Ui.label(title, "form-title"));
        if (subtitle != null) {
            getChildren().add(Ui.label(subtitle, "form-subtitle"));
        }
        getChildren().add(message);
        if (avatar != null) {
            getChildren().add(avatar);
        }
        VBox own = new VBox(8, Ui.fieldName("Your topic", ownTopic), ownTopic);
        Ui.showWhen(own, topic.valueProperty().map(chosen -> OWN_TOPIC.equals(chosen.code())));
        description.setPromptText("What is the group about?");
        description.setWrapText(true);
        description.setPrefRowCount(5);
        description.setMinHeight(130);
        Button save = Ui.wideButton(action, "primary", onAction);
        VBox.setMargin(save, new Insets(8, 0, 0, 0));
        getChildren().addAll(Ui.fieldName("Group name", name), name, Ui.fieldName("Topic", topic), topic, own,
                Ui.fieldName("Description", description), description,
                Ui.label("Optional, up to 1000 characters.", "form-hint"),
                Ui.fieldName("Website", website), website,
                Ui.label("Optional: the group's site or channel.", "form-hint"), save);
    }

    private Map<String, String> values() {
        Map<String, String> values = new TreeMap<>();
        values.put("name", text(name.getText()));
        if (topic.code() != null) {
            values.put("category", topic.code());
        }
        values.put("customCategory", text(ownTopic.getText()));
        values.put("description", text(description.getText()));
        values.put("website", text(website.getText()));
        return values;
    }

    private static String text(String typed) {
        return typed == null ? "" : typed.strip();
    }

    private void send(Session session, java.util.concurrent.Callable<Group> request, Navigator navigator) {
        message.clear();
        setDisable(true);
        session.run(request, group -> navigator.openGroup(group.id()), error -> {
            setDisable(false);
            message.error(error);
            Pages.scrollToTop(this);
        });
    }
}
