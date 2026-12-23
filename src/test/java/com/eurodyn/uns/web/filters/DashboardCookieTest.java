package com.eurodyn.uns.web.filters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import javax.servlet.http.Cookie;

import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class DashboardCookieTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    private static final byte[] OTHER_KEY = "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8);
    private static final long NOW = 1_800_000_000L;
    private static final long LATER = NOW + 3600;

    @Test
    public void valueIssuedByTheServerIsAccepted() {
        String value = DashboardCookie.createValue(37, LATER, KEY);

        assertEquals(Integer.valueOf(37), DashboardCookie.readValue(value, NOW, KEY));
    }

    @Test
    public void bareUserIdIsRejected() {
        assertNull(DashboardCookie.readValue("1", NOW, KEY));
        assertNull(DashboardCookie.readValue("37", NOW, KEY));
        assertNull(DashboardCookie.readValue("-1", NOW, KEY));
    }

    @Test
    public void valueForAnotherUserIsRejected() {
        String value = DashboardCookie.createValue(37, LATER, KEY);

        assertNull(DashboardCookie.readValue(value.replaceFirst("^37\\.", "1."), NOW, KEY));
    }

    @Test
    public void valueWithALaterExpiryIsRejected() {
        String value = DashboardCookie.createValue(37, LATER, KEY);

        assertNull(DashboardCookie.readValue(value.replace("." + LATER + ".", "." + (LATER + 1) + "."), NOW, KEY));
    }

    @Test
    public void expiredValueIsRejected() {
        String value = DashboardCookie.createValue(37, NOW, KEY);

        assertNull(DashboardCookie.readValue(value, NOW, KEY));
        assertNull(DashboardCookie.readValue(value, NOW + 1, KEY));
    }

    @Test
    public void valueSignedWithAnotherKeyIsRejected() {
        String value = DashboardCookie.createValue(37, LATER, OTHER_KEY);

        assertNull(DashboardCookie.readValue(value, NOW, KEY));
    }

    @Test
    public void valueThatIsNotWrittenTheSameWayIsRejected() {
        String value = DashboardCookie.createValue(37, LATER, KEY);

        assertNull(DashboardCookie.readValue("0" + value, NOW, KEY));
        assertNull(DashboardCookie.readValue(value + "=", NOW, KEY));
        assertNull(DashboardCookie.readValue(value.substring(0, value.length() - 1), NOW, KEY));
    }

    @Test
    public void malformedValuesAreRejected() {
        String signature = DashboardCookie.createValue(37, LATER, KEY).split("\\.")[2];

        assertNull(DashboardCookie.readValue(null, NOW, KEY));
        assertNull(DashboardCookie.readValue("", NOW, KEY));
        assertNull(DashboardCookie.readValue("abc", NOW, KEY));
        assertNull(DashboardCookie.readValue("37." + LATER, NOW, KEY));
        assertNull(DashboardCookie.readValue("37." + LATER + ".", NOW, KEY));
        assertNull(DashboardCookie.readValue("99999999999." + LATER + "." + signature, NOW, KEY));
        assertNull(DashboardCookie.readValue("9999999999." + LATER + "." + signature, NOW, KEY));
    }

    @Test
    public void attachedCookieIsReadBack() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        DashboardCookie.attach(new MockHttpServletRequest(), response, Integer.valueOf(37));

        Cookie cookie = response.getCookie(DashboardCookie.NAME);
        assertNotNull(cookie);
        assertEquals("/", cookie.getPath());
        assertEquals(DashboardCookie.MAX_AGE_SECONDS, cookie.getMaxAge());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertFalse("37".equals(cookie.getValue()));
        assertEquals(Integer.valueOf(37), DashboardCookie.readUserId(requestWith(cookie)));
    }

    @Test
    public void cookieIsSecureBehindAnHttpsProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-Proto", "https");
        MockHttpServletResponse response = new MockHttpServletResponse();

        DashboardCookie.attach(request, response, Integer.valueOf(37));

        assertTrue(response.getCookie(DashboardCookie.NAME).getSecure());
    }

    @Test
    public void forgedCookieOfARequestIsIgnored() {
        assertNull(DashboardCookie.readUserId(new MockHttpServletRequest()));
        assertNull(DashboardCookie.readUserId(requestWith(new Cookie(DashboardCookie.NAME, "37"))));
        assertNull(DashboardCookie.readUserId(requestWith(new Cookie(DashboardCookie.NAME,
                DashboardCookie.createValue(37, System.currentTimeMillis() / 1000 + 3600, OTHER_KEY)))));
    }

    @Test
    public void removedCookieExpiresAtOnce() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        DashboardCookie.remove(new MockHttpServletRequest(), response);

        Cookie cookie = response.getCookie(DashboardCookie.NAME);
        assertEquals(0, cookie.getMaxAge());
        assertEquals("", cookie.getValue());
        assertNull(DashboardCookie.readUserId(requestWith(cookie)));
    }

    private static MockHttpServletRequest requestWith(Cookie cookie) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(cookie);
        return request;
    }
}
