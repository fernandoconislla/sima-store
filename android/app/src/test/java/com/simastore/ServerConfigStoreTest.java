package com.simastore;

import com.simastore.data.local.ServerConfigStore;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ServerConfigStoreTest {
    @Test
    public void parseAndNormalize_acceptsIpAndPort() {
        ServerConfigStore.ParsedServer parsed = ServerConfigStore.parseAndNormalize("192.168.1.1:8000");
        assertNotNull(parsed);
        assertEquals("http://192.168.1.1:8000", parsed.baseUrl);
        assertEquals("192.168.1.1:8000", parsed.displayAddress);
    }

    @Test
    public void parseAndNormalize_acceptsExplicitHttpAndHttpsWithTrailingSlash() {
        ServerConfigStore.ParsedServer httpParsed = ServerConfigStore.parseAndNormalize("http://10.0.2.2:8100/");
        assertNotNull(httpParsed);
        assertEquals("http://10.0.2.2:8100", httpParsed.baseUrl);
        assertEquals("10.0.2.2:8100", httpParsed.displayAddress);

        ServerConfigStore.ParsedServer httpsParsed = ServerConfigStore.parseAndNormalize("https://sima.local:8443");
        assertNotNull(httpsParsed);
        assertEquals("https://sima.local:8443", httpsParsed.baseUrl);
        assertEquals("sima.local:8443", httpsParsed.displayAddress);
    }

    @Test
    public void parseAndNormalize_rejectsMissingOrInvalidPort() {
        assertNull(ServerConfigStore.parseAndNormalize(""));
        assertNull(ServerConfigStore.parseAndNormalize("192.168.1.1"));
        assertNull(ServerConfigStore.parseAndNormalize("192.168.1.1:0"));
        assertNull(ServerConfigStore.parseAndNormalize("192.168.1.1:70000"));
        assertNull(ServerConfigStore.parseAndNormalize("ftp://192.168.1.1:8100"));
    }
}
