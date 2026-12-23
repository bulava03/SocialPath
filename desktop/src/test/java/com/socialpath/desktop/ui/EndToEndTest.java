package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.ApiClient;
import com.socialpath.desktop.api.GroupsApi;
import com.socialpath.desktop.api.PeopleApi;
import com.socialpath.desktop.api.PostsApi;
import com.socialpath.desktop.api.RegistrationApi;
import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.settings.SavedSession;
import com.socialpath.desktop.settings.ServerAddress;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * The desktop program against a running server, the counterpart of the
 * site's browser tests in e2e/ and on the same stack: every test signs up
 * people of its own and works the real window.
 */
@Tag("e2e")
@ExtendWith(EndToEndTest.PictureOfFailure.class)
abstract class EndToEndTest {

    static final ServerAddress SERVER = ServerAddress.parse(
            System.getenv().getOrDefault("E2E_SERVER", "http://localhost:8081"));
    static final String PASSWORD = "password123";
    private static final Path PICTURES = Path.of("target", "e2e");
    /** The stack's test inbox, where all letters arrive. */
    private static final String INBOX = System.getenv().getOrDefault("MAILPIT_URL", "http://localhost:8026");
    private static final Pattern LETTER = Pattern.compile("\"ID\":\"([^\"]+)\"");
    private static final Pattern LINK = Pattern.compile("https?://[^\\s\"\\\\<]+/email/confirm\\?token=[\\w-]+");
    private static final Pattern CODE = Pattern.compile("code: (\\d{6})");

    @TempDir
    Path folder;

    private final List<Program> open = new ArrayList<>();
    private int folders;

    /**
     * Someone with an account.
     * @param login the login
     * @param name the full name, which nobody else has
     * @param phone the number, as it is stored
     * @param client requests made as them, to prepare what a test needs
     * @param folder where their program keeps its files
     */
    record Someone(String login, String name, String phone, ApiClient client, Path folder) {

        PostsApi posts() {
            return new PostsApi(client);
        }

        GroupsApi groups() {
            return new GroupsApi(client);
        }

        PeopleApi people() {
            return new PeopleApi(client);
        }
    }

    /** Saves the windows of a failed test to target/e2e. */
    static class PictureOfFailure implements AfterTestExecutionCallback {

        @Override
        public void afterTestExecution(ExtensionContext context) throws IOException {
            if (context.getExecutionException().isEmpty()) {
                return;
            }
            Files.createDirectories(PICTURES);
            List<Program> programs = ((EndToEndTest) context.getRequiredTestInstance()).open;
            for (int i = 0; i < programs.size(); i++) {
                programs.get(i).picture(PICTURES.resolve(context.getRequiredTestClass().getSimpleName() + "-"
                        + context.getRequiredTestMethod().getName() + "-" + (i + 1) + ".png"));
            }
        }
    }

    @AfterEach
    void closePrograms() {
        open.forEach(Program::close);
    }

    Program program(Path itsFolder) {
        Program program = Program.open(SERVER, itsFolder);
        open.add(program);
        return program;
    }

    Program program(Someone someone) {
        return program(someone.folder());
    }

    void close(Program program) {
        open.remove(program);
        program.close();
    }

    Path newFolder() {
        return folder.resolve("program" + ++folders);
    }

    /**
     * Signs someone up, not through the window.
     * @return them, already signed in
     */
    Someone someone() {
        String login = unique("d");
        String lastName = letters();
        String phone = phone();
        Path itsFolder = newFolder();
        SavedSession session = new SavedSession(itsFolder.resolve("session.properties"));
        ApiClient client = new ApiClient(SERVER, null, token -> session.save(SERVER, token));
        RegistrationApi registration = new RegistrationApi(client);
        Confirmation sent = registration.register(Map.of("login", login, "password", PASSWORD, "firstName", "Tester",
                "lastName", lastName, "phoneRegion", "US", "phoneNumber", phone, "email", login + "@example.com"));
        registration.confirm(sent.id(), code(phone));
        return new Someone(login, "Tester " + lastName, "+1" + phone, client, itsFolder);
    }

    /**
     * The code last sent to a number, from the server's demo phone.
     * @param phone the number without the country code
     * @return the code
     */
    static String code(String phone) {
        String messages = get(SERVER + "/dev/sms/messages?phone=%2B1" + phone);
        // The latest message comes first.
        return CODE.matcher(messages).results().map(MatchResult::group).findFirst().map(code -> code.substring(6))
                .orElseThrow(() -> new AssertionError("No code for " + phone + ": " + messages));
    }

    /**
     * Opens the link from the last letter sent to an address, as from a mail program.
     * @param address the address
     */
    static void openLinkFor(String address) {
        Matcher found = Part.await("a letter to " + address, () -> {
            Matcher id = LETTER.matcher(get(INBOX + "/api/v1/search?query=" + URLEncoder.encode("to:\"" + address
                    + "\"", StandardCharsets.UTF_8)));
            return id.find() ? id : null;
        });
        Matcher link = LINK.matcher(get(INBOX + "/api/v1/message/" + found.group(1)));
        if (!link.find()) {
            throw new AssertionError("No link in the letter to " + address);
        }
        get(link.group());
    }

    /**
     * Changes the server's database as the administrators' server would, which these tests do without.
     * @param sql the statements
     */
    static void database(String sql) {
        try {
            Process mysql = new ProcessBuilder("docker", "exec", "socialpath-e2e-mysql-1", "mysql", "-uroot", "-proot",
                    "socialpath", "-e", sql).redirectErrorStream(true).start();
            String said = new String(mysql.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (mysql.waitFor() != 0) {
                throw new AssertionError(said);
            }
        } catch (IOException e) {
            throw new AssertionError("Docker is needed for this test", e);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private static String get(String address) {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create(address)).build(), HttpResponse.BodyHandlers.ofString())
                    .body();
        } catch (IOException e) {
            throw new AssertionError("The test server is not running: " + address, e);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * Draws a photo.
     * @param color its only color
     * @return the file
     */
    File photo(Color color) throws IOException {
        BufferedImage image = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB);
        int pixel = (int) (color.getRed() * 255) << 16 | (int) (color.getGreen() * 255) << 8
                | (int) (color.getBlue() * 255);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, pixel);
            }
        }
        File file = folder.resolve("photo.png").toFile();
        ImageIO.write(image, "png", file);
        return file;
    }

    static String unique(String prefix) {
        return prefix + Long.toString(System.currentTimeMillis(), 36)
                + Integer.toString(ThreadLocalRandom.current().nextInt(36 * 36 * 36), 36);
    }

    /**
     * A name nobody has: names allow letters only.
     * @return e.g. Zqkdhsjtbeu
     */
    static String letters() {
        StringBuilder name = new StringBuilder("Zq");
        ThreadLocalRandom.current().ints(10, 'a', 'z' + 1).forEach(letter -> name.append((char) letter));
        return name.toString();
    }

    /**
     * A number nobody has confirmed, all valid ones being of one area.
     * @return ten digits
     */
    static String phone() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return "201%03d%04d".formatted(random.nextInt(200, 1000), random.nextInt(10_000));
    }
}
