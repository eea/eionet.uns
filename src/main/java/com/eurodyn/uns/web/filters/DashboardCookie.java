package com.eurodyn.uns.web.filters;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * The "unsDashboard" cookie. It remembers for 30 days which user logged in from this browser, so that the
 * personal dashboard and the events feed can be shown without a new login.
 *
 * The value is "userId.expiry.signature". The signature is an HMAC-SHA256 made with a key that only this
 * running server knows, so a value that was typed or edited by hand is ignored. The key is created at start-up
 * and kept in memory only: after a restart the cookies issued before it are no longer accepted and the user
 * logs in again.
 */
public final class DashboardCookie {

    public static final String NAME = "unsDashboard";

    static final int MAX_AGE_SECONDS = 30 * 24 * 60 * 60; // 30 days

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    /** userId.expiry (seconds since 1970).signature (32 bytes as base64url without padding). */
    private static final Pattern FORMAT = Pattern.compile("([0-9]{1,10})\\.([0-9]{1,12})\\.[A-Za-z0-9_-]{43}");

    private static final byte[] KEY = new byte[32];

    static {
        new SecureRandom().nextBytes(KEY);
    }

    private DashboardCookie() {
    }

    /** Gives the browser a cookie that remembers the user who has just logged in. */
    public static void attach(HttpServletRequest request, HttpServletResponse response, Integer userId) {
        long expiry = System.currentTimeMillis() / 1000 + MAX_AGE_SECONDS;
        response.addCookie(newCookie(request, createValue(userId.intValue(), expiry, KEY), MAX_AGE_SECONDS));
    }

    /** Tells the browser to drop the cookie. */
    public static void remove(HttpServletRequest request, HttpServletResponse response) {
        response.addCookie(newCookie(request, "", 0));
    }

    /**
     * @return the id of the remembered user, or null when the request has no cookie that this server issued
     *         and that is still valid
     */
    public static Integer readUserId(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        long now = System.currentTimeMillis() / 1000;
        for (Cookie cookie : cookies) {
            if (NAME.equals(cookie.getName())) {
                Integer userId = readValue(cookie.getValue(), now, KEY);
                if (userId != null) {
                    return userId;
                }
            }
        }
        return null;
    }

    static String createValue(int userId, long expiry, byte[] key) {
        String payload = userId + "." + expiry;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            byte[] signature = mac.doFinal((NAME + ":" + payload).getBytes(StandardCharsets.UTF_8));
            return payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign the " + NAME + " cookie", e);
        }
    }

    static Integer readValue(String value, long now, byte[] key) {
        if (value == null) {
            return null;
        }
        Matcher matcher = FORMAT.matcher(value);
        if (!matcher.matches()) {
            return null;
        }
        int userId;
        long expiry;
        try {
            userId = Integer.parseInt(matcher.group(1));
            expiry = Long.parseLong(matcher.group(2));
        } catch (NumberFormatException e) {
            return null;
        }
        // Compare with the value this server would have issued for the same user and expiry, in constant time.
        byte[] expected = createValue(userId, expiry, key).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, value.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        if (expiry <= now) {
            return null;
        }
        return Integer.valueOf(userId);
    }

    private static Cookie newCookie(HttpServletRequest request, String value, int maxAge) {
        Cookie cookie = new Cookie(NAME, value);
        cookie.setMaxAge(maxAge);
        cookie.setPath(request.getContextPath().equals("") ? "/" : request.getContextPath());
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")));
        return cookie;
    }
}
