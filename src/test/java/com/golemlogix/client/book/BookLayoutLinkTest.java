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

    @Test
    void loreBlockKeepsShortCardsIntactMidPageAndPreventsHeaderOrphans() {
        int lineH = 10;
        int loreLimit = 206 - 14 - 2; // 190
        int headerStep = lineH + 2; // 12
        int topGap = 5;
        // Mid-page (y > 28): a 4-line lore card stays whole -> needs 5 + 12 + 40 = 57 px (y <= 133 fits, y = 134 breaks)
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(4, 133, topGap, headerStep, loreLimit, lineH));
        assertTrue(BookColumnLayout.shouldBreakBeforeLoreBlock(4, 134, topGap, headerStep, loreLimit, lineH));
        // Long 8-line lore chronicle mid-page only requires 2 body lines (5 + 12 + 20 = 37 px)
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(8, loreLimit - 37, topGap, headerStep, loreLimit, lineH));
        assertTrue(BookColumnLayout.shouldBreakBeforeLoreBlock(8, loreLimit - 36, topGap, headerStep, loreLimit, lineH));
        // 1-line lore paragraph needs 5 + 12 + 10 = 27 px
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(1, loreLimit - 27, topGap, headerStep, loreLimit, lineH));
        assertTrue(BookColumnLayout.shouldBreakBeforeLoreBlock(1, loreLimit - 26, topGap, headerStep, loreLimit, lineH));
    }

    @Test
    void endOfArticleLoreBlockAvoidsOneOrTwoLineWidowSplitsAndSupportsWrappedHeaders() {
        int lineH = 10;
        int loreLimit = 206 - 14 - 2; // 190
        int headerStep = lineH + 2; // 12
        int topGap = 5;
        // At y = 113 with body text above (topGap = 5), firstBodyY = 130 -> 6 body lines fit. A final 7-line note breaks early.
        assertTrue(BookColumnLayout.shouldBreakBeforeLoreBlock(7, 113, topGap, headerStep, loreLimit, lineH, true));
        // When the note is the first text directly beneath a table/graphic (topGap = 2), do not leave the graphic page empty.
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(7, 116, 2, headerStep, loreLimit, lineH, true));
        // When another lore paragraph follows (lastParagraph = false), 6 lines on page 1 + remaining lines with next paragraph is allowed.
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(7, 113, topGap, headerStep, loreLimit, lineH, false));
        // A final 10-line note at y = 113 spills 4 lines (>= 3, not a widow) -> allowed to split cleanly across the spread.
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(10, 113, topGap, headerStep, loreLimit, lineH, true));
        // Wrapped 2-line callout header (headerStep = 22) requires 5 + 22 + 40 = 67 px for a 4-line card.
        int twoLineHeader = 2 * lineH + 2;
        assertFalse(BookColumnLayout.shouldBreakBeforeLoreBlock(4, 123, topGap, twoLineHeader, loreLimit, lineH, true));
        assertTrue(BookColumnLayout.shouldBreakBeforeLoreBlock(4, 124, topGap, twoLineHeader, loreLimit, lineH, true));
    }

    @Test
    void countVisualRowsCollapsesBulletLeadGlyphsOnSameRow() {
        assertEquals(0, BookColumnLayout.countVisualRows(new int[0]));
        // A 2-line bullet item emits 3 Line records: "•" at y=8, line 0 at y=8, line 1 at y=18 -> 2 visual rows
        assertEquals(2, BookColumnLayout.countVisualRows(new int[]{8, 8, 18}));
        // Two 1-line bullet items emit 4 Line records across only 2 visual rows
        assertEquals(2, BookColumnLayout.countVisualRows(new int[]{8, 8, 21, 21}));
        assertEquals(3, BookColumnLayout.countVisualRows(new int[]{8, 8, 18, 28}));
    }
}
