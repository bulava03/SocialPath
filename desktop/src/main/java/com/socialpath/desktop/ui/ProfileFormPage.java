package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.ContactVisibility;
import com.socialpath.desktop.model.Option;
import com.socialpath.desktop.model.ProfileForm;
import com.socialpath.desktop.model.Reference;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;

/** Personal information: the signed-in user's profile for editing. */
final class ProfileFormPage extends VBox {

    private final Session session;
    private final Navigator navigator;
    private final FormMessage message = new FormMessage();
    private final PersonForm form;
    private final AvatarPicker avatar;
    private final OptionBox phoneVisibility;
    private final OptionBox emailVisibility;

    private record Loaded(ProfileForm profile, Reference reference) {
    }

    static Page of(Session session, Navigator navigator) {
        return Page.of(session, () -> new Loaded(session.account().profile(), session.reference().reference()),
                loaded -> new ProfileFormPage(session, navigator, loaded.profile(), loaded.reference()));
    }

    private ProfileFormPage(Session session, Navigator navigator, ProfileForm profile, Reference reference) {
        this.session = session;
        this.navigator = navigator;
        getStyleClass().add("form-card");
        setMaxWidth(680);
        setMaxHeight(USE_PREF_SIZE);
        avatar = new AvatarPicker(profile.imageId(), session.images());
        phoneVisibility = visibility(reference.contactVisibilities(), profile.phoneVisibility(),
                profile.phoneConfirmed());
        emailVisibility = visibility(reference.contactVisibilities(), profile.emailVisibility(),
                profile.emailConfirmed());

        form = new PersonForm(reference);
        form.addNames();
        form.addPhone();
        form.hint(Ui.label("A new number replaces this one once you enter the code sent to it.", "form-hint"));
        form.row("Who sees it", phoneVisibility);
        form.hint(visibilityHint(phoneVisibility, profile.phoneConfirmed(),
                "Only you see it until the number is confirmed."));
        form.addEmail();
        form.hint(Ui.label("A new address has to be confirmed again with the link sent to it.", "form-hint"));
        form.row("Who sees it", emailVisibility);
        form.hint(visibilityHint(emailVisibility, profile.emailConfirmed(), "Only you see it until it is confirmed."));
        if (!profile.emailConfirmed()) {
            form.hint(Ui.link("Confirm it on the Security page", () -> navigator.openSecurity(SecurityTab.EMAIL)));
        }
        form.addAbout();
        form.fill(profile);
        Button save = Ui.button("Save", "primary", this::save);
        save.setDefaultButton(true);
        save.setMinWidth(140);
        form.hint(save);

        getChildren().addAll(Ui.label("About me", "form-title"), message, avatar, form,
                Ui.link("To my page", navigator::home));
    }

    private static OptionBox visibility(List<Option> options, ContactVisibility current, boolean confirmed) {
        OptionBox box = new OptionBox(null, options);
        box.select(current == null ? null : current.name());
        box.setDisable(!confirmed);
        return box;
    }

    private static Node visibilityHint(OptionBox box, boolean confirmed, String whenUnconfirmed) {
        Label hint = Ui.label(whenUnconfirmed, "form-hint");
        if (confirmed) {
            hint.textProperty().bind(box.valueProperty().map(Option::hint));
        }
        return hint;
    }

    private void save() {
        Map<String, String> values = form.values();
        if (!phoneVisibility.isDisabled()) {
            values.put("phoneVisibility", phoneVisibility.code());
        }
        if (!emailVisibility.isDisabled()) {
            values.put("emailVisibility", emailVisibility.code());
        }
        values.put("removeImage", String.valueOf(avatar.isRemoved()));
        message.clear();
        setDisable(true);
        session.run(() -> session.account().saveProfile(values, avatar.chosen()), saved -> {
            session.refreshUser();
            if (saved.phoneCodeSent()) {
                navigator.openSecurity(SecurityTab.PHONE);
            } else if (saved.emailLinkSent()) {
                navigator.openSecurity(SecurityTab.EMAIL);
            } else {
                navigator.home();
            }
        }, error -> {
            setDisable(false);
            message.error(error);
            Pages.scrollToTop(this);
        });
    }
}
