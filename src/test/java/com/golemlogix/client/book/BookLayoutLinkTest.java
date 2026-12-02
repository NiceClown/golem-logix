package com.golemlogix.client.book;

import com.golemlogix.system.BookInlineLinks;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BookLayoutLinkTest {

    @Test
    void parsesInlineLinkInsideItalicPreservingSurroundingText() {
        List<BookInlineLinks.Span> spans = BookInlineLinks.split(
                "§oНужен стержень Края? Ковать в [ритуале Крио-ковки](end_rod_ritual).§r");
        assertEquals(3, spans.size());
        assertEquals(new BookInlineLinks.Span("§oНужен стержень Края? Ковать в ", null), spans.get(0));
        assertEquals(new BookInlineLinks.Span("ритуале Крио-ковки", "end_rod_ritual"), spans.get(1));
        assertEquals(new BookInlineLinks.Span(".§r", null), spans.get(2));
    }

    @Test
    void leavesPlainBracketsUntouched() {
        List<BookInlineLinks.Span> spans = BookInlineLinks.split("Slots [1x Iron] keep literal text.");
        assertEquals(1, spans.size());
        assertEquals("Slots [1x Iron] keep literal text.", spans.get(0).text());
        assertNull(spans.get(0).linkTarget());
    }

    @Test
    void supportsExternalUrlLinks() {
        List<BookInlineLinks.Span> spans = BookInlineLinks.split("[Wiki](https://example.com/a-b)");
        assertEquals(List.of(new BookInlineLinks.Span("Wiki", "https://example.com/a-b")), spans);
    }
}
