package dev.sleep.auth;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

final class OAuthFlowTest {
    @Test
    void authorizationUsesOriginalPublicClientAndS256() {
        assertEquals("2889331f-62b8-4fbc-8942-a7bfe02c4e9c", MicrosoftOAuthClient.DEFAULT_CLIENT_ID);
        MicrosoftOAuthClient client = new MicrosoftOAuthClient();
        PkcePair pair = new PkceGenerator().generate();
        URI uri = client.authorizationUri(URI.create("http://localhost:12345/"), "state-value", pair);
        assertEquals("https", uri.getScheme());
        assertEquals("login.microsoftonline.com", uri.getHost());
        String query = uri.getQuery();
        assertTrue(query.contains("client_id=" + client.clientId()));
        assertTrue(query.contains("response_type=code"));
        assertTrue(query.contains("code_challenge_method=S256"));
        assertTrue(query.contains("code_challenge=" + pair.challenge()));
        assertTrue(query.contains("state=state-value"));
        assertFalse(query.contains(pair.verifier()));
        assertFalse(query.contains("client_secret"));
    }

    @Test
    void loopbackRequiresMatchingStateAndAcceptsOneCode() throws Exception {
        try (LoopbackCallbackServer server = new LoopbackCallbackServer("expected", Duration.ofSeconds(15));
             HttpClient browser = HttpClient.newHttpClient()) {
            server.start();
            URI redirect = server.redirectUri();
            assertEquals("localhost", redirect.getHost());
            assertTrue(redirect.getPort() > 0);
            assertEquals(400, status(browser, redirect, "?state=wrong&code=test"));
            assertEquals(400, status(browser, redirect, "?state=expected"));
            assertFalse(server.completion().isDone());
            assertEquals(200, status(browser, redirect, "?state=expected&code=one%2Btwo"));
            assertEquals(new OAuthCallbackResult.Success("one+two"),
                    server.completion().get(3, TimeUnit.SECONDS));
        }
    }

    private int status(HttpClient browser, URI redirect, String query) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(redirect + query))
                .timeout(Duration.ofSeconds(5)).GET().build();
        return browser.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
