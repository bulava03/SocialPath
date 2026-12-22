package com.socialpath.desktop.api;

import com.socialpath.desktop.settings.ServerAddress;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Requests to the SocialPath REST API. The methods wait for the answer, so
 * they are called off the JavaFX thread (see BackgroundTasks). They throw
 * {@link ApiException} when the server refuses and
 * {@link ServerUnavailableException} when it gives no usable answer.
 */
public class ApiClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(20);
    private static final int UNAUTHORIZED = 401;
    /** The system's name makes the session recognisable on the security page. */
    private static final String USER_AGENT = "SocialPathDesktop/0.1 (" + System.getProperty("os.name") + ")";
    /** Carries a new token when the server extends the session. */
    private static final String REFRESHED_TOKEN = "X-Auth-Token";
    private static final String NOT_SOCIALPATH = "SocialPath was not found at this address.";

    private final ServerAddress server;
    private final JsonMapper json = JsonMapper.builder().build();
    // Redirects are not followed: the API never sends them, and following one
    // could take the token to another site.
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private volatile String token;

    private record Credentials(String login, String password) {
    }

    private record SignedIn(String token, UserSummary user) {
    }

    private record Failure(String error) {
    }

    public ApiClient(ServerAddress server) {
        this.server = server;
    }

    /**
     * Checks that a SocialPath server with the API answers at the address:
     * asked who is signed in, it says nobody is, in the API's own words.
     */
    public void checkServer() {
        try {
            me();
        } catch (ApiException e) {
            if (e.getStatus() != UNAUTHORIZED) {
                throw new ServerUnavailableException(NOT_SOCIALPATH, e);
            }
        }
    }

    /**
     * Signs in; later requests are made as this user.
     * @param login a login, a confirmed phone number starting with +, or a confirmed email address
     * @param password the password
     * @return the account
     */
    public UserSummary login(String login, String password) {
        SignedIn signedIn = read(send(request("/api/auth/login")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(new Credentials(login, password))))), SignedIn.class);
        token = signedIn.token();
        return signedIn.user();
    }

    /**
     * The signed-in account.
     * @return the account
     */
    public UserSummary me() {
        return read(send(authorized("/api/auth/me").GET()), UserSummary.class);
    }

    /** Ends the session on the server and forgets the token, even if the server cannot be reached. */
    public void logout() {
        try {
            send(authorized("/api/auth/logout").POST(HttpRequest.BodyPublishers.noBody()));
        } finally {
            token = null;
        }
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
        HttpResponse<String> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServerUnavailableException("Could not connect to the server.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServerUnavailableException("The request was interrupted.", e);
        }
        if (response.statusCode() / 100 != 2) {
            throw new ApiException(response.statusCode(), errorOf(response));
        }
        response.headers().firstValue(REFRESHED_TOKEN).ifPresent(fresh -> token = fresh);
        return response;
    }

    /**
     * The API's own description of an error. An error in any other form did
     * not come from the API: another site, or a proxy in front of a stopped server.
     * @param response an answer with an error status
     * @return the description
     */
    private String errorOf(HttpResponse<String> response) {
        String error = read(response, Failure.class).error();
        if (error == null) {
            throw new ServerUnavailableException(NOT_SOCIALPATH);
        }
        return error;
    }

    private <T> T read(HttpResponse<String> response, Class<T> type) {
        T value;
        try {
            value = json.readValue(response.body(), type);
        } catch (JacksonException e) {
            throw new ServerUnavailableException(NOT_SOCIALPATH, e);
        }
        if (value == null) {
            throw new ServerUnavailableException(NOT_SOCIALPATH);
        }
        return value;
    }
}
