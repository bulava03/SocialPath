package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Friendship;
import com.socialpath.desktop.model.UserSummary;
import com.socialpath.desktop.settings.ServerAddress;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Real HTTP against a small server that answers as told. */
class ApiClientTest {

    private static final String ANNA = "{\"login\":\"anna\",\"firstName\":\"Anna\",\"lastName\":null,"
            + "\"imageId\":null,\"addedLater\":1}";

    @TempDir
    private Path folder;

    private final List<String> savedTokens = new ArrayList<>();
    private HttpServer server;
    private ApiClient client;
    private int status;
    private String answer;
    private String refreshedToken;
    private Headers received;
    private String receivedPath;
    private String receivedBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", exchange -> {
            received = exchange.getRequestHeaders();
            receivedPath = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (refreshedToken != null) {
                exchange.getResponseHeaders().set("X-Auth-Token", refreshedToken);
            }
            if (status == 302) {
                exchange.getResponseHeaders().set("Location", "/");
            }
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = new ApiClient(ServerAddress.parse("http://127.0.0.1:" + server.getAddress().getPort()), null,
                savedTokens::add);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void answerWith(int newStatus, String newAnswer) {
        status = newStatus;
        answer = newAnswer;
    }

    private void signIn() {
        answerWith(200, "{\"token\":\"first\",\"user\":" + ANNA + "}");
        client.login("anna", "pass\"word");
    }

    @Test
    void login_SendsTheCredentialsAndUsesTheTokenAfterwards() {
        signIn();
        assertEquals("POST /api/auth/login", receivedPath);
        assertEquals("{\"login\":\"anna\",\"password\":\"pass\\\"word\"}", receivedBody);
        assertTrue(received.getFirst("User-Agent").startsWith("SocialPathDesktop/"));

        answerWith(200, ANNA);
        assertEquals(new UserSummary("anna", "Anna", null, null), client.me());
        assertEquals("Bearer first", received.getFirst("Authorization"));
    }

    @Test
    void login_Refused_CarriesTheServersMessage() {
        answerWith(401, "{\"error\":\"Incorrect login or password\"}");

        ApiException error = assertThrows(ApiException.class, () -> client.login("anna", "wrong"));

        assertEquals(401, error.getStatus());
        assertEquals("Incorrect login or password", error.getMessage());
    }

    @Test
    void refreshedToken_ReplacesTheOldOne() {
        signIn();
        answerWith(200, ANNA);
        refreshedToken = "second";
        client.me();
        client.me();

        assertEquals("Bearer second", received.getFirst("Authorization"));
    }

    @Test
    void logout_ForgetsTheTokenEvenWhenTheServerFails() {
        signIn();
        answerWith(500, "oops");
        assertThrows(ServerUnavailableException.class, client::logout);

        answerWith(200, ANNA);
        client.me();
        assertNull(received.getFirst("Authorization"));
    }

    @Test
    void logout_EmptyAnswer_IsFine() {
        signIn();
        answerWith(204, "");

        assertDoesNotThrow(client::logout);
        assertEquals("POST /api/auth/logout", receivedPath);
    }

    @Test
    void checkServer_ApiSaysNobodyIsSignedIn_IsSocialPath() {
        answerWith(401, "{\"error\":\"Unauthorized\"}");

        assertDoesNotThrow(client::checkServer);
    }

    @Test
    void checkServer_AnythingElse_IsNotSocialPath() {
        // Another site's page, its own 401 and 404, and a redirect, as from a SocialPath without the API.
        Object[][] answers = {{200, "<html></html>"}, {401, "<html></html>"}, {404, "{\"error\":\"Not found\"}"},
                                 {302, ""}, {401, "{}"}, {200, "null"}};
        for (Object[] other : answers) {
            answerWith((int) other[0], (String) other[1]);

            assertThrows(ServerUnavailableException.class, client::checkServer, other[0] + " " + other[1]);
        }
    }

    @Test
    void serverIsOff_Unavailable() {
        server.stop(0);

        Exception error = assertThrows(ServerUnavailableException.class, client::checkServer);
        assertEquals("Could not connect to the server.", error.getMessage());
    }

    @Test
    void everyNewToken_IsHandedOverForSaving() {
        signIn();
        answerWith(200, ANNA);
        refreshedToken = "second";
        client.me();
        refreshedToken = null;
        client.logout();

        assertEquals(Arrays.asList("first", "second", null), savedTokens);
    }

    @Test
    void login_PhoneNotConfirmed_CarriesTheConfirmation() {
        answerWith(403, "{\"error\":\"Confirm your phone number first\",\"confirmation\":{\"id\":\"c1\","
                + "\"phone\":\"+1 201-555-0123\",\"resendIn\":60,\"newAccount\":true,\"demoInbox\":null}}");

        ConfirmationRequiredException error = assertThrows(ConfirmationRequiredException.class,
                () -> client.login("anna", "pass"));
        assertEquals("c1", error.getConfirmation().id());

        answerWith(200, "{\"token\":\"first\",\"user\":" + ANNA + "}");
        new RegistrationApi(client).confirm("c1", "123456");
        assertEquals("POST /api/registrations/c1/confirm", receivedPath);
        assertTrue(client.hasToken());
    }

    @Test
    void loginsAndSearchText_AreEncodedInAddresses() {
        PeopleApi people = new PeopleApi(client);
        answerWith(200, "{\"status\":\"REQUEST_SENT\"}");
        assertEquals(Friendship.REQUEST_SENT, people.befriend("a/b c?"));
        assertEquals("PUT /api/users/a%2Fb%20c%3F/friendship", receivedPath);

        answerWith(200, "{\"people\":[],\"groups\":[]}");
        people.search("tea & \u0436");
        assertEquals("GET /api/search?text=tea%20%26%20%D0%B6", receivedPath);
    }

    @Test
    void publish_SendsTheTextAndTheFiles() throws IOException {
        Path photo = Files.writeString(folder.resolve("my photo.png"), "PICTURE");
        answerWith(201, "{\"id\":7,\"author\":{\"login\":\"anna\",\"name\":\"Anna\"},\"text\":\"Hi\","
                + "\"createdAt\":\"2026-01-02T03:04:05Z\",\"media\":[\"m1\"],\"replies\":[],\"hiddenReplies\":0,"
                + "\"nextReplies\":0}");

        assertEquals(7, new PostsApi(client).publish(5L, "Hi \u0436", List.of(photo)).id());

        assertEquals("POST /api/posts", receivedPath);
        String boundary = received.getFirst("Content-Type").replace("multipart/form-data; boundary=", "--");
        assertTrue(receivedBody.startsWith(boundary + "\r\n"));
        assertTrue(receivedBody.endsWith(boundary + "--\r\n"));
        assertTrue(receivedBody.contains("name=\"text\"\r\n\r\nHi \u0436\r\n"));
        assertTrue(receivedBody.contains("name=\"media\"; filename=\"my photo.png\"\r\n"));
        assertTrue(receivedBody.contains("\r\n\r\nPICTURE\r\n"));
        assertTrue(receivedBody.contains("name=\"groupId\"\r\n\r\n5\r\n"));
    }
}
