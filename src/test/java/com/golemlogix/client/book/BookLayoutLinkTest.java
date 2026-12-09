package com.golemlogix.client.book;

import com.golemlogix.system.BookInlineLinks;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void splitInlineCodeStripsBackticksAndPreservesUnmatched() {
        List<BookColumnLayout.InlineCodeSpan> parts = BookColumnLayout.splitInlineCode(
                "Set `cryo_pump = ALWAYS` under `[source_providers]` and leave `unmatched.");
        assertEquals(List.of(
                new BookColumnLayout.InlineCodeSpan("Set ", false),
                new BookColumnLayout.InlineCodeSpan("cryo_pump = ALWAYS", true),
                new BookColumnLayout.InlineCodeSpan(" under ", false),
                new BookColumnLayout.InlineCodeSpan("[source_providers]", true),
                new BookColumnLayout.InlineCodeSpan(" and leave `unmatched.", false)
        ), parts);
    }

    @Test
    void splitInlineCodePreservesSurroundingFormattingCodes() {
        List<BookColumnLayout.InlineCodeSpan> parts = BookColumnLayout.splitInlineCode("§oUse `#c:glass_blocks` here§r.");
        assertEquals(List.of(
                new BookColumnLayout.InlineCodeSpan("§oUse ", false),
                new BookColumnLayout.InlineCodeSpan("#c:glass_blocks", true),
                new BookColumnLayout.InlineCodeSpan(" here§r.", false)
        ), parts);
    }

    @Test
    void orphanPreventionBreaksMultiLineParagraphWithUnderTwoLinesRemaining() {
        int lineH = 10;
        int limit = 206 - 14; // 192
        int afterTallImage = 21 + 4 + 144 + 8; // 177 -> only 15px (< 2 * LINE_H) left
        assertTrue(BookColumnLayout.shouldBreakBeforeParagraph(3, afterTallImage, limit, lineH));
        assertTrue(BookColumnLayout.shouldBreakBeforeParagraph(2, afterTallImage, limit, lineH));
        assertFalse(BookColumnLayout.shouldBreakBeforeParagraph(1, afterTallImage, limit, lineH));
        assertFalse(BookColumnLayout.shouldBreakBeforeParagraph(3, limit - 2 * lineH, limit, lineH));
    }
}
