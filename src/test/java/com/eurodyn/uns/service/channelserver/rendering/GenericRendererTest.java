package com.eurodyn.uns.service.channelserver.rendering;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.eurodyn.uns.model.Channel;
import com.eurodyn.uns.model.ChannelMetadataElement;
import com.eurodyn.uns.model.MetadataElement;
import com.eurodyn.uns.model.RDFThing;

/**
 * The content of a channel that has no stylesheet: the events of the channel written as a list.
 */
public class GenericRendererTest {

    private static final String TITLE = "http://purl.org/rss/1.0/title";
    private static final String DESCRIPTION = "http://purl.org/rss/1.0/description";
    private static final String SCRIPT = "<script>alert(document.domain)</script>";

    @Test
    public void normalEventIsALinkWithItsTexts() throws Exception {
        String html = render(event("http://example.org/events/1", "Envelope released", "Air quality 2026"));

        assertEquals("<ul>\n\t<li>\n"
                + "<span>TITLE: </span><a href=\"http://example.org/events/1\" target=\"_blank\">Envelope released</a>\n\n"
                + "<p><span>DESCRIPTION: </span>Air quality 2026</p>\n"
                + "\t</li>\n</ul>\n", html);
    }

    @Test
    public void markupInTheTextsOfAnEventIsShownAsText() throws Exception {
        String html = render(event("http://example.org/events/1", "Deadline moved" + SCRIPT, "New date" + SCRIPT));

        assertFalse(html, html.contains("<script"));
        assertTrue(html, html.contains(">Deadline moved&lt;script&gt;alert(document.domain)&lt;/script&gt;</a>"));
        assertTrue(html, html.contains("</span>New date&lt;script&gt;alert(document.domain)&lt;/script&gt;</p>"));
    }

    @Test
    public void scriptAddressOfAnEventIsNotALink() throws Exception {
        String html = render(event("javascript:alert(document.domain)", "Quarterly summary", "Open the link"));

        assertFalse(html, html.contains("<a "));
        assertFalse(html, html.contains("javascript:"));
        assertTrue(html, html.contains("<span>TITLE: </span>Quarterly summary\n"));
    }

    @Test
    public void addressOfAnEventCannotAddAttributesToTheLink() throws Exception {
        String html = render(event("http://example.org/x\" onmouseover=\"alert(1)", "Title", "Text"));

        assertTrue(html, html.contains("<a href=\"http://example.org/x&quot; onmouseover=&quot;alert(1)\" target=\"_blank\">"));
    }

    @Test
    public void markupInTheNameOfAFieldIsShownAsText() throws Exception {
        String field = "http://example.org/schema#<img src=x onerror=alert(1)>";
        RDFThing event = event("http://example.org/events/1", "Title", "Text");
        event.getMetadata().put(field, new ArrayList<String>(Arrays.asList("value")));

        String html = new GenericRenderer().render(channel(TITLE, field), things(event));

        assertFalse(html, html.contains("<img") || html.contains("<IMG"));
        assertTrue(html, html.contains("<span>&lt;IMG SRC=X ONERROR=ALERT(1)&gt;: </span>value"));
    }

    private static String render(RDFThing event) throws Exception {
        return new GenericRenderer().render(channel(TITLE, DESCRIPTION), things(event));
    }

    private static RDFThing event(String address, String title, String description) {
        RDFThing event = new RDFThing(address, "http://purl.org/rss/1.0/item");
        event.getMetadata().put(TITLE, new ArrayList<String>(Arrays.asList(title)));
        event.getMetadata().put(DESCRIPTION, new ArrayList<String>(Arrays.asList(description)));
        return event;
    }

    private static Map<String, RDFThing> things(RDFThing event) {
        Map<String, RDFThing> things = new LinkedHashMap<String, RDFThing>();
        things.put(event.getExt_id(), event);
        return things;
    }

    /** A channel without a stylesheet that shows the given fields, in this order. */
    private static Channel channel(String... fields) {
        List<ChannelMetadataElement> elements = new ArrayList<ChannelMetadataElement>();
        for (int i = 0; i < fields.length; i++) {
            ChannelMetadataElement element = new ChannelMetadataElement();
            element.setMetadataElement(new MetadataElement(fields[i]));
            element.setVisible(Boolean.TRUE);
            element.setAppearanceOrder(Integer.valueOf(i + 1));
            elements.add(element);
        }
        Channel channel = new Channel();
        channel.setMetadataElements(elements);
        return channel;
    }
}
