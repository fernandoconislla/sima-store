package com.simastore.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
