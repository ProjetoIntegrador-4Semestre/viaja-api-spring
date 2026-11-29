package com.senac.viajaapi;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitFilterTest {
    @Test
    void blocksAuthenticationRequestsAfterConfiguredLimit() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, false);

        assertEquals(204, execute(filter, "/auth/login", "127.0.0.1", null).getStatus());
        assertEquals(204, execute(filter, "/auth/login", "127.0.0.1", null).getStatus());
        MockHttpServletResponse blocked = execute(filter, "/auth/login", "127.0.0.1", null);

        assertEquals(429, blocked.getStatus());
        assertEquals("60", blocked.getHeader("Retry-After"));
        assertEquals("no-store", blocked.getHeader("Cache-Control"));
        assertTrue(blocked.getContentAsString().contains("Too many authentication requests"));
    }

    @Test
    void leavesApplicationEndpointsOutsideAuthenticationLimit() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, false);

        assertEquals(204, execute(filter, "/trips", "127.0.0.1", null).getStatus());
        assertEquals(204, execute(filter, "/trips", "127.0.0.1", null).getStatus());
    }

    @Test
    void usesForwardedClientOnlyWhenExplicitlyTrusted() throws Exception {
        RateLimitFilter trusted = new RateLimitFilter(1, true);
        RateLimitFilter untrusted = new RateLimitFilter(1, false);

        assertEquals(204, execute(trusted, "/auth/login", "10.0.0.2", "198.51.100.10").getStatus());
        assertEquals(204, execute(trusted, "/auth/login", "10.0.0.2", "198.51.100.11").getStatus());
        assertEquals(429, execute(trusted, "/auth/login", "10.0.0.2", "198.51.100.10").getStatus());

        assertEquals(204, execute(untrusted, "/auth/login", "10.0.0.2", "198.51.100.10").getStatus());
        assertEquals(429, execute(untrusted, "/auth/login", "10.0.0.2", "198.51.100.11").getStatus());
    }

    private MockHttpServletResponse execute(RateLimitFilter filter, String path, String remoteAddress, String forwarded)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        request.setRemoteAddr(remoteAddress);
        if (forwarded != null) {
            request.addHeader("X-Forwarded-For", forwarded);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (currentRequest, currentResponse) ->
                ((HttpServletResponse) currentResponse).setStatus(204));
        return response;
    }
}
