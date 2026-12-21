package com.golemlogix.client.book;

import com.golemlogix.system.BookInlineLinks;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookDualColumnAndCompactionTest {

    private static final Pattern STR_FIELD = Pattern.compile("\"([a-z_]+)\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern INT_FIELD = Pattern.compile("\"([a-z_]+)\"\\s*:\\s*(-?\\d+)");
    private static final Pattern PARENTS_FIELD = Pattern.compile("\"parents\"\\s*:\\s*\\[([^\\]]*)]");
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");

    private record ParsedEntry(String id, String categoryId, int x, int y, List<String> parents,
                               String requires, String secret, List<String> textLines, List<List<String>> pages) {
    }

    private record ParsedCategory(String id, boolean rightSide, List<ParsedEntry> entries) {
    }

    @Test
    void parsesCategorySideAttributeWithLeftDefault() {
        assertFalse(BookColumnLayout.isRightSide(null));
        assertFalse(BookColumnLayout.isRightSide(""));
        assertFalse(BookColumnLayout.isRightSide("left"));
        assertTrue(BookColumnLayout.isRightSide("right"));
        assertTrue(BookColumnLayout.isRightSide(" RIGHT "));
    }

    @Test
    void compactsSparseGeneratorColumnsWithSingleIntegration() {
        Map<Integer, Integer> map = BookColumnLayout.compactColumns(List.of(0, 0, 0, 6, 6));
        assertEquals(Map.of(0, 0, 6, 1), map);
    }

    @Test
    void compactsSparseGeneratorColumnsWithMultipleIntegrations() {
        Map<Integer, Integer> map = BookColumnLayout.compactColumns(List.of(0, 2, 4, 5, 2, 0, 5));
        assertEquals(Map.of(0, 0, 2, 1, 4, 2, 5, 3), map);
    }

    @Test
    void compactsContiguousAndEmptyColumnsSafely() {
        assertEquals(Map.of(), BookColumnLayout.compactColumns(List.of()));
        assertEquals(Map.of(0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6),
                BookColumnLayout.compactColumns(List.of(0, 1, 2, 3, 4, 5, 6)));
        assertEquals(Map.of(-2, 0, 0, 1, 3, 2), BookColumnLayout.compactColumns(List.of(3, -2, 0)));
    }

    @Test
    void dualColumnFrameFitsScreenAtAllGuiScales() {
        int[][] viewports = {
                {1280, 720}, // 1280x720 scale 1
                {640, 360},  // 1280x720 scale 2
                {427, 240},  // 1280x720 scale 3
                {320, 180},  // 1280x720 scale 4
                {480, 270}   // 1920x1080 scale 4
        };
        int bookW = 380, bookH = 240;
        for (int[] vp : viewports) {
            int sw = vp[0], sh = vp[1];
            float k = BookColumnLayout.bookScale(sw, sh, bookW, bookH);
            int ox = Math.round((sw - bookW * k) / 2f);
            int oy = Math.round((sh - bookH * k) / 2f);
            assertTrue(ox - 34f * k >= 0f, "Left active tab clipped at " + sw + "x" + sh);
            assertTrue(ox + (bookW + 34f) * k <= sw, "Right active tab clipped at " + sw + "x" + sh);
            assertTrue(oy - 6f * k >= 0f, "Top brass corner clipped at " + sw + "x" + sh);
            assertTrue(oy + (bookH + 6f) * k <= sh, "Bottom brass corner clipped at " + sw + "x" + sh);
        }
    }

    private static final Pattern META_LORE_WORD = Pattern.compile(
            "(?iu)(?<![\\p{L}])(\u043b\u043e\u0440[\u0430-\u044f\u0451]*|lore)(?![\\p{L}])");
    private static final Pattern FOURTH_WALL_NOTE_WORD = Pattern.compile(
            "(?iu)(?<![\\p{L}])(minecraft|modpack[s]?|gameplay|vanilla|spawn[s]?|drops|flat\\s+wither|"
                    + "\u043a\u0440\u0435\u043c\u043d\u0438[\u0439\u044f\u044e\u0435\u043c]|\u0440\u0430\u0434\u0438\u0441\u0442[\u0430-\u044f\u0451]*|\u043c\u043e\u0431[\u0430-\u044f\u0451]*|\u0441\u043f\u0430\u0432\u043d[\u0430-\u044f\u0451]*|\u0434\u0440\u043e\u043f[\u0430-\u044f\u0451]*|\u043c\u043e\u0434\u043f\u0430\u043a[\u0430-\u044f\u0451]*)(?![\\p{L}])");

    @Test
    void grimoireUsesInWorldOldMasterNotesWithoutMetaLoreFraming() throws IOException {
        String enLang = Files.readString(Path.of("src/main/resources/assets/golem_logix/lang/en_us.json"), StandardCharsets.UTF_8);
        String ruLang = Files.readString(Path.of("src/main/resources/assets/golem_logix/lang/ru_ru.json"), StandardCharsets.UTF_8);
        assertTrue(enLang.contains("\"gui.golem_logix.book.lore\": \"Old Master's Notes\""),
                "en_us.json must use Old Master's Notes header");
        assertTrue(ruLang.contains("\"gui.golem_logix.book.lore\": \"\u0417\u0430\u043f\u0438\u0441\u043a\u0438 \u0441\u0442\u0430\u0440\u043e\u0433\u043e \u043c\u0430\u0441\u0442\u0435\u0440\u0430\""),
                "ru_ru.json must use the localized Old Master's Notes heading");
        assertFalse(enLang.contains("Workshop Lore"), "en_us.json must not expose meta 'Workshop Lore'");
        assertFalse(ruLang.contains("\u041b\u043e\u0440 \u043c\u0430\u0441\u0442\u0435\u0440\u0441\u043a\u043e\u0439"), "ru_ru.json must not show the old placeholder heading");

        for (Path mdPath : List.of(Path.of("docs/guidebook/en_us.md"), Path.of("docs/guidebook/ru_ru.md"))) {
            boolean inComment = false;
            int lineNo = 0;
            for (String raw : Files.readAllLines(mdPath, StandardCharsets.UTF_8)) {
                lineNo++;
                String line = raw.trim();
                if (line.startsWith("<!--") && !line.endsWith("-->")) {
                    inComment = true;
                    continue;
                }
                if (inComment) {
                    if (line.endsWith("-->")) {
                        inComment = false;
                    }
                    continue;
                }
                if (line.startsWith("<!--") && line.endsWith("-->")) {
                    continue;
                }
                assertFalse(META_LORE_WORD.matcher(line).find(),
                        mdPath + ":" + lineNo + " must not contain the internal lore label: " + line);
                if (line.startsWith(">> ")) {
                    assertFalse(line.contains("Golem Logix"),
                            mdPath + ":" + lineNo + " master's note must stay in-world without mod title: " + line);
                    assertFalse(FOURTH_WALL_NOTE_WORD.matcher(line).find(),
                            mdPath + ":" + lineNo + " master's note must avoid gamer slang or modern silicon/radio anachronisms: " + line);
                }
            }
        }
    }

    @Test
    void dualColumnStructureAndGeneratorVerticalLanesAreValidInEnAndRu() throws IOException {
        Path enPath = Path.of("docs/guidebook/en_us.md");
        Path ruPath = Path.of("docs/guidebook/ru_ru.md");
        for (Path checkNoEmDash : List.of(
                enPath,
                ruPath,
                Path.of("docs/guidebook/README.md"),
                Path.of("CHANGELOG.md"),
                Path.of("src/main/resources/assets/golem_logix/lang/en_us.json"),
                Path.of("src/main/resources/assets/golem_logix/lang/ru_ru.json")
        )) {
            if (Files.exists(checkNoEmDash)) {
                assertFalse(Files.readString(checkNoEmDash, StandardCharsets.UTF_8).contains("\u2014"),
                        checkNoEmDash + " must not contain em-dashes (U+2014)");
            }
        }

        List<ParsedCategory> en = parseMarkdown(enPath);
        List<ParsedCategory> ru = parseMarkdown(ruPath);

        assertBookStructure(en, "en_us");
        assertBookStructure(ru, "ru_ru");

        assertEquals(en.size(), ru.size(), "EN and RU category counts must match");
        for (int ci = 0; ci < en.size(); ci++) {
            ParsedCategory ec = en.get(ci);
            ParsedCategory rc = ru.get(ci);
            assertEquals(ec.id(), rc.id());
            assertEquals(ec.rightSide(), rc.rightSide());
            assertEquals(ec.entries().size(), rc.entries().size(), "Entry count mismatch in " + ec.id());
            for (int ei = 0; ei < ec.entries().size(); ei++) {
                ParsedEntry e1 = ec.entries().get(ei);
                ParsedEntry e2 = rc.entries().get(ei);
                assertEquals(e1.id(), e2.id());
                assertEquals(e1.x(), e2.x());
                assertEquals(e1.y(), e2.y());
                assertEquals(e1.parents(), e2.parents());
                assertEquals(e1.requires(), e2.requires());
                assertEquals(e1.secret(), e2.secret());
                boolean enHasLore = e1.textLines().stream().anyMatch(l -> l.startsWith(">> "));
                boolean ruHasLore = e2.textLines().stream().anyMatch(l -> l.startsWith(">> "));
                assertEquals(enHasLore, ruHasLore, "EN/RU >> lore presence mismatch on entry " + e1.id());
            }
        }
    }

    private static void assertBookStructure(List<ParsedCategory> cats, String lang) {
        List<String> leftIds = new ArrayList<>();
        List<String> rightIds = new ArrayList<>();
        Set<String> seenCats = new HashSet<>();
        Map<String, ParsedEntry> entriesById = new HashMap<>();

        for (ParsedCategory c : cats) {
            assertTrue(seenCats.add(c.id()), lang + ": duplicate category id " + c.id());
            if (c.rightSide()) {
                rightIds.add(c.id());
            } else {
                leftIds.add(c.id());
            }
            for (ParsedEntry e : c.entries()) {
                assertFalse(entriesById.containsKey(e.id()), lang + ": duplicate entry id " + e.id());
                entriesById.put(e.id(), e);
            }
        }

        assertTrue(leftIds.size() >= 2, lang + ": expected left categories");
        assertEquals("basics", leftIds.get(0), lang + ": Basics must be first left tab");
        assertEquals("cryo_generators", leftIds.get(1), lang + ": Cryo-Source Generators must be second left tab");
        assertEquals(List.of("botania", "thaumaturge", "occultism", "ars_nouveau", "neovitae", "create"),
                rightIds, lang + ": right column must contain all 6 mod integration tabs");

        ParsedCategory genCat = cats.stream().filter(c -> "cryo_generators".equals(c.id())).findFirst().orElse(null);
        assertNotNull(genCat, lang + ": missing cryo_generators category");
        Map<String, ParsedEntry> genEntries = new HashMap<>();
        for (ParsedEntry e : genCat.entries()) {
            genEntries.put(e.id(), e);
        }
        for (ParsedEntry e : genCat.entries()) {
            for (String pid : e.parents()) {
                ParsedEntry parent = genEntries.get(pid);
                assertNotNull(parent, lang + ": cryo_generators parent must be in same category: " + pid);
                assertEquals(parent.x(), e.x(), lang + ": cryo_generators link must stay strictly vertical for " + e.id());
                assertEquals(parent.y() + 1, e.y(), lang + ": cryo_generators link must flow top-to-bottom for " + e.id());
            }
        }

        for (ParsedEntry e : entriesById.values()) {
            for (String pid : e.parents()) {
                assertTrue(entriesById.containsKey(pid), lang + ": unknown parent " + pid + " in " + e.id());
            }
            for (String line : e.textLines()) {
                for (BookInlineLinks.Span span : BookInlineLinks.split(line)) {
                    String target = span.linkTarget();
                    if (target == null || target.startsWith("https://") || target.startsWith("http://")) {
                        continue;
                    }
                    assertTrue(entriesById.containsKey(target),
                            lang + ": broken inline link [" + span.text() + "](" + target + ") in " + e.id());
                }
            }
        }

        int loreEntries = 0;
        for (ParsedEntry e : entriesById.values()) {
            for (String line : e.textLines()) {
                assertFalse(line.contains("—"), lang + ": entry " + e.id() + " must not contain em-dashes: " + line);
            }
            boolean hasEntryLore = false;
            List<List<String>> pages = e.pages();
            for (int pi = 0; pi < pages.size(); pi++) {
                boolean seenLoreOnPage = false;
                for (String pLine : pages.get(pi)) {
                    if (pLine.startsWith(">> ")) {
                        seenLoreOnPage = true;
                        hasEntryLore = true;
                        if (!"lore".equals(e.id()) && !"secret_hint".equals(e.id())) {
                            assertEquals(pages.size() - 1, pi,
                                    lang + ": lore block must appear on the final page of entry " + e.id());
                        }
                    } else if (seenLoreOnPage) {
                        throw new AssertionError(lang + ": mechanic line follows lore block in " + e.id() + ": " + pLine);
                    }
                }
            }
            if (hasEntryLore) {
                loreEntries++;
            }
        }
        assertTrue(loreEntries >= 30, lang + ": expected dedicated >> lore blocks across at least 30 entries, got " + loreEntries);
    }

    private static List<ParsedCategory> parseMarkdown(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<ParsedCategory> cats = new ArrayList<>();
        ParsedCategory currentCat = null;
        ParsedEntry currentEntry = null;
        List<String> currentPageLines = null;
        String pendingTarget = null;
        boolean inComment = false;

        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("<!--") && !line.endsWith("-->")) {
                inComment = true;
                continue;
            }
            if (inComment) {
                if (line.endsWith("-->")) {
                    inComment = false;
                }
                continue;
            }
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("<!--") && line.endsWith("-->")) {
                String body = line.substring(4, line.length() - 3).trim();
                if (body.startsWith("{")) {
                    if ("cat".equals(pendingTarget)) {
                        String id = strField(body, "id");
                        boolean right = BookColumnLayout.isRightSide(strField(body, "side"));
                        currentCat = new ParsedCategory(id, right, new ArrayList<>());
                        cats.add(currentCat);
                    } else if ("entry".equals(pendingTarget) && currentCat != null) {
                        currentEntry = new ParsedEntry(
                                strField(body, "id"),
                                currentCat.id(),
                                intField(body, "x"),
                                intField(body, "y"),
                                parentsField(body),
                                strField(body, "requires"),
                                strField(body, "secret"),
                                new ArrayList<>(),
                                new ArrayList<>());
                        currentCat.entries().add(currentEntry);
                        currentPageLines = null;
                    } else if (pendingTarget == null && currentEntry != null) {
                        currentPageLines = new ArrayList<>();
                        currentEntry.pages().add(currentPageLines);
                    }
                }
                pendingTarget = null;
                continue;
            }
            pendingTarget = null;
            if (line.startsWith("## ")) {
                pendingTarget = "cat";
                currentEntry = null;
                currentPageLines = null;
            } else if (line.startsWith("### ")) {
                pendingTarget = "entry";
                currentPageLines = null;
            } else if (line.startsWith("#### ")) {
                pendingTarget = "page";
                if (currentEntry != null) {
                    currentPageLines = new ArrayList<>();
                    currentEntry.pages().add(currentPageLines);
                }
            } else if (!line.startsWith("# ") && currentEntry != null) {
                currentEntry.textLines().add(line);
                if (currentPageLines != null) {
                    currentPageLines.add(line);
                }
            }
        }
        return cats;
    }

    private static String strField(String json, String key) {
        Matcher m = STR_FIELD.matcher(json);
        while (m.find()) {
            if (key.equals(m.group(1))) {
                return m.group(2);
            }
        }
        return "";
    }

    private static int intField(String json, String key) {
        Matcher m = INT_FIELD.matcher(json);
        while (m.find()) {
            if (key.equals(m.group(1))) {
                return Integer.parseInt(m.group(2));
            }
        }
        return 0;
    }

    private static List<String> parentsField(String json) {
        Matcher m = PARENTS_FIELD.matcher(json);
        if (!m.find()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        Matcher q = QUOTED.matcher(m.group(1));
        while (q.find()) {
            out.add(q.group(1));
        }
        return out;
    }
}
