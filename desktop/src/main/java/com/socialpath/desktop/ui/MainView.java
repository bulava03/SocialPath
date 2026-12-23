package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.UserSummary;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

/** The window of a signed-in user: the header with the menu above the current page. */
class MainView extends BorderPane {

    private static final KeyCombination BACK = new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN);
    private static final KeyCombination RELOAD = new KeyCodeCombination(KeyCode.F5);

    private final Session session;
    private final Navigator navigator;

    MainView(Session session, Runnable onSignOut) {
        this.session = session;
        getStyleClass().add("page");
        navigator = new Navigator(session, this::setCenter);
        setTop(header(onSignOut));
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (BACK.match(event)) {
                navigator.back();
                event.consume();
            } else if (RELOAD.match(event)) {
                navigator.reload();
                event.consume();
            }
        });
        addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.BACK) {
                navigator.back();
            }
        });
        navigator.home();
    }

    private HBox header(Runnable onSignOut) {
        Button back = Ui.button("\u2190", "header-button", navigator::back);
        back.setTooltip(new Tooltip("Back (Alt+Left)"));
        back.setAccessibleText("Back");
        back.disableProperty().bind(navigator.canGoBackProperty().not());
        Button reload = Ui.button("\u21bb", "header-button", navigator::reload);
        reload.setTooltip(new Tooltip("Reload (F5)"));
        reload.setAccessibleText("Reload");
        Hyperlink brand = Ui.link("SocialPath", navigator::home);
        brand.getStyleClass().add("brand");

        HBox header = new HBox(8, back, reload, brand, Ui.spacer(), menu(onSignOut));
        header.getStyleClass().add("page-header");
        return header;
    }

    private MenuButton menu(Runnable onSignOut) {
        Avatar avatar = new Avatar(40);
        MenuButton menu = new MenuButton();
        menu.setGraphic(avatar);
        menu.setAccessibleText("Menu");
        menu.getStyleClass().add("avatar-menu");
        show(session.userProperty().get(), avatar);
        session.userProperty().addListener((property, before, now) -> show(now, avatar));
        menu.getItems().addAll(item("My page", navigator::home),
                item("Personal information", navigator::openProfileForm),
                item("Settings", () -> navigator.openSecurity(SecurityTab.PASSWORD)),
                item("Create a group", navigator::openNewGroup),
                new SeparatorMenuItem(), item("Log out", onSignOut));
        return menu;
    }

    private void show(UserSummary user, Avatar avatar) {
        avatar.show(user.imageId(), session.images());
    }

    private static MenuItem item(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(event -> action.run());
        return item;
    }

    void close() {
        session.end();
        navigator.close();
    }
}
