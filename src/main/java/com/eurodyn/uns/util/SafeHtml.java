package com.eurodyn.uns.util;

import org.springframework.web.util.HtmlUtils;

import java.util.Locale;

/**
 * Helpers for putting the content of an event into a page. That content comes from the systems that send
 * notifications and from external feeds, so the browser must show it as text and must never read it as markup or
 * run it as a script.
 */
public final class SafeHtml {

    /** Put in front of an address that a browser would run as a script. No browser opens or runs the result. */
    private static final String UNSAFE_PREFIX = "unsafe:";

    /** The starts of the addresses that a browser runs as a script instead of opening a page. */
    private static final String[] SCRIPT_SCHEMES = {"javascript:", "vbscript:"};

    /** Length of the longest entry of {@link #SCRIPT_SCHEMES}: no more characters of a value need to be read. */
    private static final int LONGEST_SCRIPT_SCHEME = 11;

    private SafeHtml() {
    }

    /**
     * Makes a text safe to write into a page: the browser shows it as text, whatever it contains.
     *
     * @param text the text, may be null
     * @return the text with the HTML special characters escaped, or null
     */
    public static String text(String text) {
        return text == null ? null : HtmlUtils.htmlEscape(text, "UTF-8");
    }

    /**
     * Writes the title of an event as a link to the event. Only a web address becomes a link; with any other
     * address the title is written as text without a link.
     *
     * @param address the address of the event
     * @param title the text to show; a missing title is written as the word null, as it was before
     * @return the HTML to write into the page
     */
    public static String link(String address, String title) {
        if (!isWebAddress(address)) {
            return String.valueOf(text(title));
        }
        return "<a href=\"" + text(address) + "\" target=\"_blank\">" + text(title) + "</a>";
    }

    /**
     * Tells whether an address may be used as a link in a page.
     *
     * @param address the address, may be null
     * @return true for an address that starts with http:// or https://
     */
    public static boolean isWebAddress(String address) {
        if (address == null) {
            return false;
        }
        String start = address.trim().toLowerCase(Locale.ROOT);
        return start.startsWith("http://") || start.startsWith("https://");
    }

    /**
     * Tells whether a browser would run a value as a script when the value is used as the address of a link.
     * A browser ignores blanks and control characters in front of an address, tabs and line breaks inside it, and
     * the case of its letters, so they are ignored here too.
     *
     * @param value the value, may be null
     * @return true when the value starts with javascript: or vbscript:
     */
    public static boolean isScriptAddress(String value) {
        if (value == null) {
            return false;
        }
        StringBuilder start = new StringBuilder();
        for (int i = 0; i < value.length() && start.length() < LONGEST_SCRIPT_SCHEME; i++) {
            char c = value.charAt(i);
            boolean ignored = start.length() == 0 ? c <= ' ' : c == '\t' || c == '\n' || c == '\r';
            if (!ignored) {
                start.append(Character.toLowerCase(c));
            }
        }
        for (String scheme : SCRIPT_SCHEMES) {
            if (start.indexOf(scheme) == 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Makes a value harmless before it is given to a stylesheet. The stylesheet decides which value becomes the
     * address of a link, so the link cannot be checked where it is written. A value that a browser would run as a
     * script gets a prefix that makes it an address no browser opens; the text stays readable. Any other value is
     * returned as it is.
     *
     * @param value the value, may be null
     * @return the value, with the prefix when it is a script address
     */
    public static String defuse(String value) {
        return isScriptAddress(value) ? UNSAFE_PREFIX + value : value;
    }
}
