package com.simastore.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.Game;
import com.simastore.data.model.User;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Device-side regression: the candidate must be the SIMA JSON catalog. */
@RunWith(AndroidJUnit4.class)
public class ServerConfigurationProbeTest {
    @Test public void acceptsValidCatalogAndRejectsHtmlLookalike() throws Exception {
        assertTrue(probeFakeServer("[{\"id\":1001}]", "application/json"));
        assertFalse(probeFakeServer("<html>Not SIMA</html>", "text/html"));
        assertFalse(probeFakeServer("{\"status\":\"ok\"}", "application/json"));
        assertTrue("A recovered server can be verified again without changing IP",
                probeFakeServer("[{\"id\":1001}]", "application/json"));
    }

    @Test public void expiredJwtRetriesPublicCatalogAsGuestOnce() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ServerConfigStore config = new ServerConfigStore(app);
        CatalogConnectionState network = new CatalogConnectionState(app);
        SessionStore session = new SessionStore(app);
        String previousAddress = config.getBaseUrl().startsWith("https://")
                ? "https://" + config.getDisplayAddress() : config.getDisplayAddress();
        String priorToken = session.getToken();
        User priorUser = session.getUser();
        boolean oldManual = network.isManuallyOffline();
        boolean oldOffline = network.isOffline();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(7000);
            config.saveAddress("127.0.0.1:" + server.getLocalPort());
            network.setManuallyOffline(false);
            network.setOffline(false);
            session.saveSession("invalid-demo-token", new User(101, "Alice", "alice@test.local"));
            Future<?> serving = executor.submit(() -> {
                try {
                    for (int attempt = 0; attempt < 2; attempt++) {
                        try (Socket client = server.accept()) {
                            client.setSoTimeout(7000);
                            BufferedReader reader = new BufferedReader(new InputStreamReader(
                                    client.getInputStream(), StandardCharsets.US_ASCII));
                            String line;
                            boolean bearer = false;
                            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                                if (line.toLowerCase(java.util.Locale.ROOT).startsWith(
                                        "authorization: bearer ")) bearer = true;
                            }
                            if (attempt == 0 && !bearer) throw new AssertionError("First request must have JWT");
                            if (attempt == 1 && bearer) throw new AssertionError("Retry must be guest");
                            String body = attempt == 0 ? "{\"detail\":\"Invalid token\"}"
                                    : "[{\"id\":1001,\"title\":\"Demo\",\"price\":12.0,\"currency\":\"USD\",\"image\":\"demo\",\"purchased\":false}]";
                            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                            String status = attempt == 0 ? "401 Unauthorized" : "200 OK";
                            String headers = "HTTP/1.1 " + status
                                    + "\r\nContent-Type: application/json\r\nContent-Length: "
                                    + bytes.length + "\r\nConnection: close\r\n\r\n";
                            OutputStream output = client.getOutputStream();
                            output.write(headers.getBytes(StandardCharsets.US_ASCII));
                            output.write(bytes);
                            output.flush();
                        }
                    }
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            CountDownLatch completed = new CountDownLatch(1);
            AtomicReference<List<Game>> games = new AtomicReference<>();
            AtomicReference<ApiException> error = new AtomicReference<>();
            new ApiClient(app).getGames("", new ApiCallback<List<Game>>() {
                @Override public void onSuccess(List<Game> value) {
                    games.set(value);
                    completed.countDown();
                }
                @Override public void onError(ApiException value) {
                    error.set(value);
                    completed.countDown();
                }
            });
            assertTrue(completed.await(8, TimeUnit.SECONDS));
            serving.get(8, TimeUnit.SECONDS);
            assertTrue("Unexpected API error: " + error.get(), error.get() == null);
            assertNotNull(games.get());
            assertEquals(1, games.get().size());
            assertFalse(games.get().get(0).isPurchased());
            assertFalse(session.isLoggedIn());
        } finally {
            executor.shutdownNow();
            if (previousAddress != null && !previousAddress.isEmpty())
                config.saveAddress(previousAddress);
            else config.clear();
            session.clear();
            if (priorUser != null && priorToken != null && !priorToken.isEmpty())
                session.saveSession(priorToken, priorUser);
            network.setOffline(oldOffline);
            network.setManuallyOffline(oldManual);
        }
    }

    private static boolean probeFakeServer(String body, String contentType) throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(7000);
            Future<?> serving = executor.submit(() -> {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(7000);
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {}
                    byte[] data = body.getBytes(StandardCharsets.UTF_8);
                    String headers = "HTTP/1.1 200 OK\r\nContent-Type: " + contentType
                            + "\r\nContent-Length: " + data.length
                            + "\r\nConnection: close\r\n\r\n";
                    OutputStream out = client.getOutputStream();
                    out.write(headers.getBytes(StandardCharsets.US_ASCII));
                    out.write(data);
                    out.flush();
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            });
            boolean result = ServerConfigDialog.verifyCatalog(
                    "http://127.0.0.1:" + server.getLocalPort());
            serving.get(10, TimeUnit.SECONDS);
            return result;
        } finally {
            executor.shutdownNow();
        }
    }
}
