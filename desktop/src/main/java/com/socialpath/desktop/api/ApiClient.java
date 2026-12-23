package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Confirmation;
import com.socialpath.desktop.model.UserSummary;
import com.socialpath.desktop.settings.ServerAddress;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Requests to the SocialPath REST API. The methods wait for the answer, so
 * they are called off the JavaFX thread (see BackgroundTasks). They throw
 * {@link ApiException} when the server refuses and
 * {@link ServerUnavailableException} when it gives no usable answer.
 */
public class ApiClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(20);
    /** Long enough for a large video over a slow connection. */
    private static final Duration FILE_TIMEOUT = Duration.ofMinutes(30);
    /** The status of a request that needs signing in (again). */
    public static final int UNAUTHORIZED = 401;
    /** The system's name makes the session recognisable on the settings page. */
    private static final String USER_AGENT = "SocialPathDesktop/1.0 (" + System.getProperty("os.name") + ")";
    /** Carries a new token when the server extends the session. */
    private static final String REFRESHED_TOKEN = "X-Auth-Token";
    private static final String NO_API = "SocialPath is not available right now.";

    private final ServerAddress server;
    private final JsonMapper json = JsonMapper.builder().build();
    // Redirects are not followed: the API never sends them, and following one
    // could take the token to another site.
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final Consumer<String> tokenListener;
    private volatile String token;

    private record Credentials(String login, String password) {
    }

    private record SignedIn(String token, UserSummary user) {
    }

    private record Failure(String error, Confirmation confirmation, String appealPass) {
    }

    /**
     * A client with nobody signed in.
     * @param server the server
     */
    public ApiClient(ServerAddress server) {
        this(server, null, changed -> { });
    }

    /**
     * A client that continues a saved session.
     * @param server the server
     * @param token the saved token, or null
     * @param tokenListener is told every new token, and null when there is none any more
     */
    public ApiClient(ServerAddress server, String token, Consumer<String> tokenListener) {
        this.server = server;
        this.token = token;
        this.tokenListener = tokenListener;
    }

    /**
     * A client for a user with a blocked account, who may only see the decisions about them.
     * @param pass the pass that came instead of signing in; it is not saved
     * @return the client
     */
    public ApiClient withPass(String pass) {
        return new ApiClient(server, pass, changed -> { });
    }

    /**
     * An address on the server, to open in the browser.
     * @param path the path
     * @return the full address
     */
    public String link(String path) {
        return server.resolve(path).toString();
    }

    public boolean hasToken() {
        return token != null;
    }

    /**
     * Signs in; later requests are made as this user.
     * @param login a login, a confirmed phone number starting with +, or a confirmed email address
     * @param password the password
     * @return the account
     */
    public UserSummary login(String login, String password) {
        return signIn("/api/auth/login", new Credentials(login, password));
    }

    /**
     * Sends whatever proves who the user is: a password, or the code of a registration.
     * @param path where to
     * @param proof the body
     * @return the account now signed in
     */
    UserSummary signIn(String path, Object proof) {
        SignedIn signedIn = read(send(request(path)
                .header("Content-Type", "application/json")
                .POST(json(proof))), SignedIn.class);
        changeToken(signedIn.token());
        return signedIn.user();
    }

    /**
     * The signed-in account.
     * @return the account
     */
    public UserSummary me() {
        return get("/api/auth/me", UserSummary.class);
    }

    /** Ends the session on the server and forgets the token, even if the server cannot be reached. */
    public void logout() {
        try {
            send(authorized("/api/auth/logout").POST(HttpRequest.BodyPublishers.noBody()));
        } finally {
            changeToken(null);
        }
    }

    /** Forgets the token of a session the server has already ended. */
    public void forgetToken() {
        changeToken(null);
    }

    <T> T get(String path, Class<T> type) {
        return read(send(authorized(path).GET()), type);
    }

    <T> List<T> getList(String path, Class<T> itemType) {
        return parse(send(authorized(path).GET()),
                json.getTypeFactory().constructCollectionType(List.class, itemType));
    }

    <T> T post(String path, Object body, Class<T> type) {
        return read(send(withJson(authorized(path), body)), type);
    }

    void post(String path, Object body) {
        send(withJson(authorized(path), body));
    }

    <T> T put(String path, Class<T> type) {
        return read(send(authorized(path).PUT(HttpRequest.BodyPublishers.noBody())), type);
    }

    <T> T put(String path, Object body, Class<T> type) {
        return read(send(authorized(path).header("Content-Type", "application/json").PUT(json(body))), type);
    }

    void put(String path) {
        send(authorized(path).PUT(HttpRequest.BodyPublishers.noBody()));
    }

    <T> T delete(String path, Class<T> type) {
        return read(send(authorized(path).DELETE()), type);
    }

    void delete(String path) {
        send(authorized(path).DELETE());
    }

    <T> T upload(String path, MultipartBody form, Class<T> type) {
        return read(send(authorized(path)
                .timeout(FILE_TIMEOUT)
                .header("Content-Type", form.contentType())
                .POST(form.publisher())), type);
    }

    byte[] download(String path) {
        return successful(exchange(authorized(path).GET(), HttpResponse.BodyHandlers.ofByteArray())).body();
    }

    void download(String path, Path target) {
        successful(exchange(authorized(path).timeout(FILE_TIMEOUT).GET(), HttpResponse.BodyHandlers.ofFile(target)));
    }

    /**
     * Makes any text, such as a login, fit to be a part of a path or a query.
     * @param text the text
     * @return the encoded text
     */
    static String encode(Object text) {
        return URLEncoder.encode(text.toString(), StandardCharsets.UTF_8).replace("+", "%20");
    }

    private void changeToken(String changed) {
        token = changed;
        tokenListener.accept(changed);
    }

    private HttpRequest.BodyPublisher json(Object body) {
        return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
    }

    private HttpRequest.Builder withJson(HttpRequest.Builder request, Object body) {
        return body == null ? request.POST(HttpRequest.BodyPublishers.noBody())
                : request.header("Content-Type", "application/json").POST(json(body));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(server.resolve(path))
                .timeout(ANSWER_TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT);
    }

    private HttpRequest.Builder authorized(String path) {
        HttpRequest.Builder request = request(path);
        String current = token;
        return current == null ? request : request.header("Authorization", "Bearer " + current);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        HttpResponse<String> response = exchange(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw refusal(response);
        }
        return response;
    }

    private <T> HttpResponse<T> exchange(HttpRequest.Builder request, HttpResponse.BodyHandler<T> handler) {
        HttpResponse<T> response;
        String used = token;
        try {
            response = http.send(request.build(), handler);
        } catch (IOException e) {
            throw new ServerUnavailableException("Could not connect to SocialPath. Check your internet connection.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServerUnavailableException("The request was interrupted.", e);
        }
        // An answer that arrives after signing out must not bring the token back.
        response.headers().firstValue(REFRESHED_TOKEN)
                .filter(fresh -> used != null && used.equals(token))
                .ifPresent(this::changeToken);
        return response;
    }

    private static <T> HttpResponse<T> successful(HttpResponse<T> response) {
        if (response.statusCode() / 100 != 2) {
            throw new ApiException(response.statusCode(), "The file could not be loaded.");
        }
        return response;
    }

    /**
     * The API's own description of an error. An error in any other form did
     * not come from the API: another site, or a proxy in front of a stopped server.
     * @param response an answer with an error status
     * @return the error to throw
     */
    private ApiException refusal(HttpResponse<String> response) {
        Failure failure = read(response, Failure.class);
        if (failure.error() == null) {
            throw new ServerUnavailableException(NO_API);
        }
        if (failure.appealPass() != null) {
            return new AccountBlockedException(response.statusCode(), failure.error(), failure.appealPass());
        }
        return failure.confirmation() == null ? new ApiException(response.statusCode(), failure.error())
                : new ConfirmationRequiredException(response.statusCode(), failure.error(), failure.confirmation());
    }

    private <T> T read(HttpResponse<String> response, Class<T> type) {
        return parse(response, json.constructType(type));
    }

    private <T> T parse(HttpResponse<String> response, JavaType type) {
        T value;
        try {
            value = json.readValue(response.body(), type);
        } catch (JacksonException e) {
            throw new ServerUnavailableException(NO_API, e);
        }
        if (value == null) {
            throw new ServerUnavailableException(NO_API);
        }
        return value;
    }
}
