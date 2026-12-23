package com.eurodyn.uns.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SafeHtmlTest {

    private static final String SCRIPT_ADDRESS = "javascript:alert(document.domain)";

    @Test
    public void markupInATextIsShownAsText() {
        assertEquals("New date&lt;script&gt;alert(1)&lt;/script&gt;", SafeHtml.text("New date<script>alert(1)</script>"));
        assertEquals("&lt;img src=x onerror=alert(1)&gt;", SafeHtml.text("<img src=x onerror=alert(1)>"));
    }

    @Test
    public void specialCharactersOfATextAreEscaped() {
        assertEquals("Jones &amp; Co &lt;Reporting unit&gt;, 5 &lt; 7, &quot;quoted&quot; and it&#39;s",
                SafeHtml.text("Jones & Co <Reporting unit>, 5 < 7, \"quoted\" and it's"));
    }

    @Test
    public void plainTextAndOtherAlphabetsAreUnchanged() {
        assertEquals("Envelope released: Air quality 2026", SafeHtml.text("Envelope released: Air quality 2026"));
        assertEquals("\u0395\u03bb\u03bb\u03b7\u03bd\u03b9\u03ba\u03ac, \u010de\u0161tina",
                SafeHtml.text("\u0395\u03bb\u03bb\u03b7\u03bd\u03b9\u03ba\u03ac, \u010de\u0161tina"));
        assertNull(SafeHtml.text(null));
    }

    @Test
    public void webAddressBecomesALink() {
        assertEquals("<a href=\"https://example.org/envelopes/42\" target=\"_blank\">Envelope released</a>",
                SafeHtml.link("https://example.org/envelopes/42", "Envelope released"));
        assertEquals("<a href=\"http://example.org/events?a=1&amp;b=2\" target=\"_blank\">Dataset changed</a>",
                SafeHtml.link("http://example.org/events?a=1&b=2", "Dataset changed"));
    }

    @Test
    public void scriptAddressDoesNotBecomeALink() {
        assertEquals("Quarterly summary", SafeHtml.link(SCRIPT_ADDRESS, "Quarterly summary"));
        assertEquals("Quarterly summary", SafeHtml.link("urn:example:event:1", "Quarterly summary"));
        assertEquals("Quarterly summary", SafeHtml.link(null, "Quarterly summary"));
    }

    @Test
    public void addressCannotAddAttributesToTheLink() {
        String link = SafeHtml.link("http://example.org/x\" onmouseover=\"alert(1)", "Title");

        assertEquals("<a href=\"http://example.org/x&quot; onmouseover=&quot;alert(1)\" target=\"_blank\">Title</a>", link);
    }

    @Test
    public void titleOfALinkIsShownAsText() {
        String link = SafeHtml.link("https://example.org/1", "Deadline <img src=x onerror=alert(1)>");

        assertEquals("<a href=\"https://example.org/1\" target=\"_blank\">Deadline &lt;img src=x onerror=alert(1)&gt;</a>", link);
    }

    @Test
    public void onlyHttpAndHttpsAreWebAddresses() {
        assertTrue(SafeHtml.isWebAddress("http://example.org/1"));
        assertTrue(SafeHtml.isWebAddress("HTTPS://example.org/1"));
        assertTrue(SafeHtml.isWebAddress("  https://example.org/1"));
        assertFalse(SafeHtml.isWebAddress(SCRIPT_ADDRESS));
        assertFalse(SafeHtml.isWebAddress("data:text/html,<script>alert(1)</script>"));
        assertFalse(SafeHtml.isWebAddress("//example.org/1"));
        assertFalse(SafeHtml.isWebAddress("example.org/http://"));
        assertFalse(SafeHtml.isWebAddress(""));
        assertFalse(SafeHtml.isWebAddress(null));
    }

    @Test
    public void scriptAddressIsRecognisedInTheSpellingsABrowserAccepts() {
        assertTrue(SafeHtml.isScriptAddress(SCRIPT_ADDRESS));
        assertTrue(SafeHtml.isScriptAddress("JaVaScRiPt:alert(1)"));
        assertTrue(SafeHtml.isScriptAddress("  javascript:alert(1)"));
        assertTrue(SafeHtml.isScriptAddress("\u0001\tjavascript:alert(1)"));
        assertTrue(SafeHtml.isScriptAddress("java\tscript:alert(1)"));
        assertTrue(SafeHtml.isScriptAddress("java\r\nscript:alert(1)"));
        assertTrue(SafeHtml.isScriptAddress("vbscript:msgbox(1)"));
    }

    @Test
    public void ordinaryValuesAreNotScriptAddresses() {
        assertFalse(SafeHtml.isScriptAddress("https://example.org/javascript:alert(1)"));
        assertFalse(SafeHtml.isScriptAddress("Envelope released: Air quality 2026"));
        assertFalse(SafeHtml.isScriptAddress("A note about javascript: it is not used here"));
        assertFalse(SafeHtml.isScriptAddress("java script: two words"));
        assertFalse(SafeHtml.isScriptAddress("javascript"));
        assertFalse(SafeHtml.isScriptAddress(""));
        assertFalse(SafeHtml.isScriptAddress(null));
    }

    @Test
    public void scriptAddressGivenToAStylesheetIsMadeHarmless() {
        assertEquals("unsafe:" + SCRIPT_ADDRESS, SafeHtml.defuse(SCRIPT_ADDRESS));
        assertEquals("unsafe: JavaScript:alert(1)", SafeHtml.defuse(" JavaScript:alert(1)"));
        assertFalse(SafeHtml.isScriptAddress(SafeHtml.defuse(SCRIPT_ADDRESS)));
    }

    @Test
    public void otherValuesGivenToAStylesheetAreUnchanged() {
        assertEquals("https://example.org/envelopes/42", SafeHtml.defuse("https://example.org/envelopes/42"));
        assertEquals("Jones & Co <Reporting unit>", SafeHtml.defuse("Jones & Co <Reporting unit>"));
        assertNull(SafeHtml.defuse(null));
    }
}
