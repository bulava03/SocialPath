package com.socialpath.desktop.ui;

import atlantafx.base.theme.PrimerLight;
import com.socialpath.desktop.SocialPathApp;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.settings.SavedTheme;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.imageio.ImageIO;

/** The whole program in a window of its own, as SocialPathApp opens it, worked by a test. */
class Program extends Part implements AutoCloseable {

    private static boolean started;
    /** How the computer is said to be set. */
    private static volatile boolean deviceIsDark;

    private final Stage stage;
    private final AppWindow window;
    private final BackgroundTasks tasks;

    private Program(Stage stage, AppWindow window, BackgroundTasks tasks) {
        super("the window", () -> List.of(window));
        this.stage = stage;
        this.window = window;
        this.tasks = tasks;
    }

    /**
     * Opens the program.
     * @param server the server
     * @param folder where it keeps the session and the theme; opened with the same one, it continues where it was
     * @return the program
     */
    static Program open(ServerAddress server, Path folder) {
        start();
        deviceIsDark = false;
        return onScreen(() -> {
            BackgroundTasks tasks = new BackgroundTasks(Platform::runLater);
            AppWindow window = new AppWindow(server, new SavedSession(folder.resolve("session.properties")),
                    new SavedTheme(folder.resolve("theme.json")), tasks, address -> { },
                    () -> deviceIsDark);
            Scene scene = new Scene(window, 1200, 800);
            scene.getStylesheets().add(Objects.requireNonNull(SocialPathApp.class.getResource("app.css"))
                    .toExternalForm());
            Stage stage = new Stage();
            stage.getIcons().addAll(SocialPathApp.icons());
            stage.setTitle("SocialPath");
            stage.setScene(scene);
            window.open();
            stage.show();
            return new Program(stage, window, tasks);
        });
    }

    private static synchronized void start() {
        if (!started) {
            CompletableFuture<Void> ready = new CompletableFuture<>();
            Platform.startup(() -> ready.complete(null));
            ready.join();
            Platform.setImplicitExit(false);
            started = true;
        }
        onScreen(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            return true;
        });
    }

    /**
     * Does something on the JavaFX thread and waits for it.
     * @param action what to do
     * @param <T> the type of its result
     * @return its result
     */
    static <T> T onScreen(Callable<T> action) {
        CompletableFuture<T> done = new CompletableFuture<>();
        Runnable step = () -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        };
        if (Platform.isFxApplicationThread()) {
            // A step within a step: waiting for its turn would never end.
            step.run();
        } else {
            Platform.runLater(step);
        }
        try {
            return done.get(30, TimeUnit.SECONDS);
        } catch (InterruptedException | TimeoutException e) {
            throw new AssertionError("The program does not respond", e);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof AssertionError failed ? failed : new AssertionError(e.getCause());
        }
    }

    /**
     * Chooses from the menu under the avatar.
     * @param item the item
     */
    void menu(String item) {
        await("the menu item " + item, () -> all(MenuButton.class).stream().flatMap(menu -> menu.getItems().stream())
                .filter(each -> item.equals(each.getText())).findFirst().map(each -> {
                    fire(each);
                    return true;
                }).orElse(null));
    }

    private static void fire(MenuItem item) {
        item.fire();
    }

    /**
     * Scrolls the page.
     * @param share 0 for its top, 1 for its end
     */
    void scroll(double share) {
        onScreen(() -> {
            all(Page.class).getFirst().scroll().setVvalue(share);
            return true;
        });
    }

    /**
     * A color of the theme now shown.
     * @param name its name in app.css, without -sp-
     * @return whether the window's own stylesheet sets it, and to what; null in Classic
     */
    String themeColor(String name) {
        return onScreen(() -> window.getStylesheets().stream().map(Program::text)
                .map(css -> css.replaceAll("(?s).*-sp-" + name + ":([^;]*);.*", "$1")).findFirst().orElse(null));
    }

    private static String text(String dataAddress) {
        return new String(Base64.getDecoder().decode(dataAddress.substring(dataAddress.indexOf(',') + 1)),
                StandardCharsets.UTF_8);
    }

    /**
     * Sets the computer to dark or light windows, and brings this one to the front.
     * @param dark whether to dark
     */
    void setDevice(boolean dark) {
        deviceIsDark = dark;
        onScreen(() -> {
            window.activated();
            return true;
        });
    }

    /**
     * Waits for a picture of one color behind the panels.
     * @param color the color
     */
    void hasBackground(Color color) {
        await("a photo behind the panels", () -> {
            Region picture = (Region) all(Backdrop.class).getFirst().getChildren().getFirst();
            return picture.getBackground() != null && !picture.getBackground().getImages().isEmpty()
                    && isOf(picture.getBackground().getImages().getFirst().getImage(), color) ? true : null;
        });
    }

    /**
     * Saves how the window looks, to see why a test failed.
     * @param file a PNG file
     */
    void picture(Path file) {
        onScreen(() -> {
            Image shown = stage.getScene().snapshot(null);
            int width = (int) shown.getWidth();
            int height = (int) shown.getHeight();
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            int[] pixels = new int[width * height];
            shown.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            image.setRGB(0, 0, width, height, pixels, 0, width);
            return ImageIO.write(image, "png", file.toFile());
        });
    }

    @Override
    public void close() {
        onScreen(() -> {
            window.close();
            stage.close();
            return true;
        });
        tasks.close();
    }
}
