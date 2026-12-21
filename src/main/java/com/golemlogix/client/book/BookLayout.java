package com.golemlogix.client.book;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.AtlasBlueprint;
import com.golemlogix.system.BookInlineLinks;
import com.golemlogix.system.RecipeItems;
import com.golemlogix.system.Recipes;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Guide book page geometry, text pagination, pre-built page view models, and layout auditor.
 */
final class BookLayout {
    static final int W = 380, H = 240;
    static final int PAGE_W = 160, PAGE_H = 206;
    static final int LEFT_PAGE_X = 16, RIGHT_PAGE_X = 204, PAGES_Y = 16;
    static final int LINE_H = 10;

    static final int INK = 0xFF3B2A18;
    static final int INK_GOLD = 0xFF8A5A0B;
    static final int INK_DIM = 0xFF7A6446;
    /** What the book's "&l" marks: a deep copper ink in place of Minecraft's bold, which smears dense (Cyrillic) letters together. */
    static final int INK_EMPHASIS = 0xFF8E2F12;
    static final int INK_CODE = 0xFF284E5A;
    static final int INK_LINK = 0xFF106878;
    static final int INK_LORE_TITLE = 0xFF632F6B;
    static final int INK_LORE = 0xFF4D364A;

    enum Kind {TEXT, CRAFTING, IMAGE, RITUAL, BLUEPRINT, TABLE, SPOTLIGHT, CHECKLIST, TASKS, LINKS}

    record Line(FormattedCharSequence seq, int x, int y, int color, byte lore) {
    }

    record Grid(ItemStack[][] cells, ItemStack result) {
    }

    record RitualRow(List<ItemStack> inputs, ItemStack station, List<ItemStack> outputs) {
    }

    record RitualData(List<RitualRow> rows, List<FormattedCharSequence> condition) {
    }

    static int ritualRowWidth(RitualRow row) {
        return row.inputs().size() * 18 + (row.station().isEmpty() ? 0 : 30) + 24 + row.outputs().size() * 18;
    }

    static boolean ritualRowWraps(RitualRow row) {
        return ritualRowWidth(row) > PAGE_W - 12;
    }

    static int ritualBlockHeight(RitualData r) {
        int h = 0;
        for (RitualRow row : r.rows()) {
            h += ritualRowWraps(row) ? 44 : 22;
        }
        return Math.max(20, h - 2);
    }

    record ImageData(Identifier texture, int size) {
    }

    record TableData(int[] widths, List<List<FormattedCharSequence>> headerCells, int headerLines,
                     List<List<List<FormattedCharSequence>>> rows, int[] rowLines, int totalHeight) {
    }

    record ChecklistRow(Item item, ItemStack icon, String name, int need) {
    }

    record ChecklistData(AtlasBlueprint.Variant variant, List<ChecklistRow> rows, ItemStack optionalIcon, String optionalName) {
    }

    record TaskRow(String id, List<FormattedCharSequence> pendingLines, List<FormattedCharSequence> doneLines) {
    }

    record TasksData(List<TaskRow> rows, int totalHeight) {
    }

    record LinkButton(String label, String url) {
    }

    record LinksData(List<LinkButton> buttons, int totalHeight) {
    }

    record View(Kind kind, JsonObject data, List<FormattedCharSequence> headingLines, List<Line> lines, int hh, Object extra) {
    }

    private static final Pattern AMPERSAND_CODE = Pattern.compile("(?i)&([0-9a-fk-or])");

    private BookLayout() {
    }

    /** Converts only legacy "&<code>" formatting prefixes to "§<code>", leaving literal "&" (e.g. "Flint & Steel") intact. */
    private static String translateCodes(String s) {
        return AMPERSAND_CODE.matcher(s).replaceAll("§$1");
    }

    static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/gui/book/" + name + ".png");
    }

    /**
     * Text with "§" codes (the book uses "&") -> a component of pieces with their own styles. Wrapping such a component does not
     * lose or mix up the formatting (in a line with codes inside, bold text "leaked" past &r and the width was measured wrong).
     * "&l" is drawn in the emphasis ink, not bold (see INK_EMPHASIS).
     */
    static MutableComponent styled(String s) {
        MutableComponent out = Component.empty();
        Style style = Style.EMPTY;
        for (BookInlineLinks.Span span : BookInlineLinks.split(s)) {
            if (span.linkTarget() == null) {
                style = appendFormatted(out, span.text(), style, Style.EMPTY);
            } else {
                Style linkStyle = style.withColor(INK_LINK).withUnderlined(true).withInsertion(span.linkTarget());
                appendFormatted(out, span.text(), linkStyle, linkStyle);
            }
        }
        return out;
    }

    private static Style appendFormatted(MutableComponent out, String s, Style startStyle, Style resetStyle) {
        Style style = startStyle;
        StringBuilder seg = new StringBuilder();
        for (BookColumnLayout.InlineCodeSpan part : BookColumnLayout.splitInlineCode(s)) {
            if (part.code()) {
                Style codeStyle = style.getInsertion() != null ? style : style.withColor(INK_CODE);
                out.append(Component.literal(part.text()).withStyle(codeStyle));
                continue;
            }
            String text = part.text();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '§' && i + 1 < text.length()) {
                    if (seg.length() > 0) {
                        out.append(Component.literal(seg.toString()).withStyle(style));
                        seg.setLength(0);
                    }
                    ChatFormatting f = ChatFormatting.getByCode(Character.toLowerCase(text.charAt(++i)));
                    if (f == ChatFormatting.BOLD) {
                        style = style.withColor(INK_EMPHASIS);
                    } else if (f == ChatFormatting.GOLD) {
                        style = style.withColor(INK_GOLD);
                    } else if (f != null) {
                        style = f == ChatFormatting.RESET ? resetStyle : style.applyLegacyFormat(f);
                    }
                    continue;
                }
                seg.append(c);
            }
            if (seg.length() > 0) {
                out.append(Component.literal(seg.toString()).withStyle(style));
                seg.setLength(0);
            }
        }
        return style;
    }

    private static int countRows(List<Line> lines) {
        return BookColumnLayout.countVisualRows(lines.stream().mapToInt(Line::y).toArray());
    }

    private static int chunkLimitFor(int chunkIndex, int firstLimitY, int limitY, int tightenChunkIndex, int tightenedLimitY) {
        int base = chunkIndex == 0 ? firstLimitY : limitY;
        return chunkIndex == tightenChunkIndex ? tightenedLimitY : base;
    }

    /** Splits paragraphs into page lines; balances 1-2 line continuation-page widows when needed. */
    private static List<List<Line>> flow(Font font, List<String> paras, int startY, int limitY, int firstLimitY) {
        List<List<Line>> base = flowPass(font, paras, startY, limitY, firstLimitY, -1, limitY);
        if (base.size() >= 2) {
            int tailRows = countRows(base.get(base.size() - 1));
            if (tailRows == 1 || tailRows == 2) {
                int penIdx = base.size() - 2;
                int basePenLimit = penIdx == 0 ? firstLimitY : limitY;
                for (int step = 1; step <= 6; step++) {
                    int candidateLimit = basePenLimit - step * LINE_H;
                    if (candidateLimit < 28) {
                        break;
                    }
                    List<List<Line>> cand = flowPass(font, paras, startY, limitY, firstLimitY, penIdx, candidateLimit);
                    if (cand.size() == base.size()
                            && !cand.get(penIdx).isEmpty()
                            && (penIdx == 0 || countRows(cand.get(penIdx)) >= 3)
                            && countRows(cand.get(cand.size() - 1)) >= 3) {
                        return cand;
                    }
                }
            }
        }
        return base;
    }

    private static List<List<Line>> flowPass(Font font, List<String> paras, int startY, int limitY, int firstLimitY,
                                             int tightenChunkIndex, int tightenedLimitY) {
        List<List<Line>> chunks = new ArrayList<>();
        List<Line> cur = new ArrayList<>();
        int y = startY;
        int limit = chunkLimitFor(0, firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
        boolean inLore = false;
        for (int pIdx = 0; pIdx < paras.size(); pIdx++) {
            String raw = paras.get(pIdx);
            if (raw.startsWith("~ ")) {
                String para = translateCodes(raw.substring(2));
                List<FormattedCharSequence> wrapped = font.split(styled(para), PAGE_W - 22);
                int loreLimit = limit - 2;
                if (!inLore) {
                    List<FormattedCharSequence> headerWrapped = font.split(
                            Component.translatable("gui.golem_logix.book.lore"), PAGE_W - 22);
                    if (headerWrapped.isEmpty()) {
                        headerWrapped = List.of(FormattedCharSequence.EMPTY);
                    }
                    int headerStep = headerWrapped.size() * LINE_H + 2;
                    boolean lastPara = pIdx == paras.size() - 1;
                    int topGap = cur.isEmpty() ? 2 : 5;
                    if (BookColumnLayout.shouldBreakBeforeLoreBlock(wrapped.size(), y, topGap, headerStep, loreLimit, LINE_H, lastPara)) {
                        chunks.add(cur);
                        cur = new ArrayList<>();
                        y = 8;
                        limit = chunkLimitFor(chunks.size(), firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
                        loreLimit = limit - 2;
                        topGap = 2;
                    }
                    y += topGap;
                    for (int hi = 0; hi < headerWrapped.size(); hi++) {
                        cur.add(new Line(headerWrapped.get(hi), 16, y, INK_LORE_TITLE, (byte) (hi == 0 ? 1 : 3)));
                        y += LINE_H;
                    }
                    y += 2;
                    inLore = true;
                } else if (BookColumnLayout.shouldBreakBeforeParagraph(wrapped.size(), y, loreLimit, LINE_H)) {
                    chunks.add(cur);
                    cur = new ArrayList<>();
                    y = 10;
                    limit = chunkLimitFor(chunks.size(), firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
                    loreLimit = limit - 2;
                }
                for (int i = 0; i < wrapped.size(); i++) {
                    if (y + LINE_H > loreLimit) {
                        chunks.add(cur);
                        cur = new ArrayList<>();
                        y = 10;
                        limit = chunkLimitFor(chunks.size(), firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
                        loreLimit = limit - 2;
                    }
                    cur.add(new Line(wrapped.get(i), 10, y, INK_LORE, (byte) 2));
                    y += LINE_H;
                }
                y += 3;
                continue;
            }
            if (inLore) {
                inLore = false;
                y += 4;
            }
            String para = translateCodes(raw);
            int indent = 0;
            int color = INK;
            String lead = null;
            if (para.startsWith("# ")) {
                para = para.substring(2);
                color = INK_GOLD;
                y += 4;
            } else if (para.startsWith("• ") || para.startsWith("- ")) {
                para = para.substring(2);
                indent = 8;
                lead = "•";
            }
            List<FormattedCharSequence> wrapped = font.split(styled(para), PAGE_W - 12 - indent);
            if (BookColumnLayout.shouldBreakBeforeParagraph(wrapped.size(), y, limit, LINE_H)) {
                chunks.add(cur);
                cur = new ArrayList<>();
                y = 8;
                limit = chunkLimitFor(chunks.size(), firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
            }
            for (int i = 0; i < wrapped.size(); i++) {
                if (y + LINE_H > limit) {
                    chunks.add(cur);
                    cur = new ArrayList<>();
                    y = 8;
                    limit = chunkLimitFor(chunks.size(), firstLimitY, limitY, tightenChunkIndex, tightenedLimitY);
                }
                if (lead != null && i == 0) {
                    cur.add(new Line(Component.literal(lead).getVisualOrderText(), 6, y, INK_GOLD, (byte) 0));
                }
                cur.add(new Line(wrapped.get(i), 6 + indent, y, color, (byte) 0));
                y += LINE_H;
            }
            y += 3;
        }
        chunks.add(cur);
        return chunks;
    }

    /** Resolves all visible pages of an entry into pre-measured two-page spread views. */
    static List<View> buildViews(Font font, BookModel.Entry entry) {
        List<View> out = new ArrayList<>();
        for (JsonObject p : entry.pages) {
            if (!BookModel.pageVisible(p)) {
                continue;
            }
            Kind kind = kindOf(p.get("type").getAsString());
            String title = p.has("title") ? p.get("title").getAsString() : null;
            Object extra = null;
            switch (kind) {
                case CRAFTING -> {
                    Grid grid = resolveGrid(p);
                    extra = grid;
                    if (title == null) {
                        title = grid.result().isEmpty() ? "?" : grid.result().getHoverName().getString();
                    }
                }
                case SPOTLIGHT -> {
                    ItemStack item = parseStack(p.get("item").getAsString());
                    extra = item;
                    if (title == null) {
                        title = item.getHoverName().getString();
                    }
                }
                case IMAGE -> extra = new ImageData(tex(p.get("texture").getAsString()), p.has("size") ? p.get("size").getAsInt() : 144);
                case RITUAL -> extra = buildRitual(font, p);
                case TABLE -> extra = buildTable(font, p);
                case CHECKLIST -> extra = buildChecklist(p);
                case TASKS -> extra = buildTasks(font, p);
                case LINKS -> extra = buildLinks(p);
                default -> {
                }
            }
            List<String> text = BookModel.strings(p, "text");
            List<FormattedCharSequence> headingLines = title == null ? List.of() : font.split(styled(title), PAGE_W - 12);
            int hh = title == null ? 0 : 7 + headingLines.size() * LINE_H + 4;
            int start = textStartY(kind, hh, extra);
            List<List<Line>> chunks = flow(font, text, start, PAGE_H - 14, PAGE_H - 14);
            for (int i = 0; i < chunks.size(); i++) {
                if (i == 0) {
                    out.add(new View(kind, p, headingLines, chunks.get(0), hh, extra));
                } else {
                    out.add(new View(Kind.TEXT, p, List.of(), chunks.get(i), 0, null));
                }
            }
        }
        if (out.size() % 2 == 1) {
            out.add(new View(Kind.TEXT, new JsonObject(), List.of(), List.of(), 0, null));
        }
        return out;
    }

    private static Kind kindOf(String type) {
        return switch (type) {
            case "crafting" -> Kind.CRAFTING;
            case "image" -> Kind.IMAGE;
            case "ritual" -> Kind.RITUAL;
            case "blueprint" -> Kind.BLUEPRINT;
            case "table" -> Kind.TABLE;
            case "spotlight" -> Kind.SPOTLIGHT;
            case "checklist" -> Kind.CHECKLIST;
            case "tasks" -> Kind.TASKS;
            case "links" -> Kind.LINKS;
            default -> Kind.TEXT;
        };
    }

    /** Vertical offset where body text begins beneath a page's heading and graphics. */
    private static int textStartY(Kind kind, int hh, Object extra) {
        return switch (kind) {
            case TEXT -> hh > 0 ? hh + 2 : 8;
            case CRAFTING -> hh + 6 + 54 + 12;
            case IMAGE -> (hh > 0 ? hh + 4 : 8) + ((ImageData) extra).size() + 8;
            case RITUAL -> {
                RitualData r = (RitualData) extra;
                int condLines = r.condition().size();
                yield hh + 8 + ritualBlockHeight(r) + (condLines > 0 ? condLines * LINE_H + 6 : 0) + 6;
            }
            case BLUEPRINT -> hh + 14 + 72 + 10;
            case TABLE -> hh + 4 + ((TableData) extra).totalHeight() + 8;
            case SPOTLIGHT -> hh + 6 + 48 + 10;
            case CHECKLIST -> {
                ChecklistData cl = (ChecklistData) extra;
                int rows = cl.rows().size() + (cl.optionalIcon() != null ? 1 : 0);
                yield hh + 4 + rows * 20 + 18 + 24 + 8;
            }
            case TASKS -> hh + 4 + ((TasksData) extra).totalHeight() + 6;
            case LINKS -> hh + 6 + ((LinksData) extra).totalHeight() + 6;
        };
    }

    // ----------------------------------------------------------------- page data builders

    private static Grid resolveGrid(JsonObject d) {
        ItemStack[][] cells = new ItemStack[9][];
        for (int i = 0; i < 9; i++) {
            cells[i] = new ItemStack[0];
        }
        ItemStack result = ItemStack.EMPTY;
        if (d.has("recipe")) {
            var level = Minecraft.getInstance().level;
            Identifier id = Identifier.tryParse(d.get("recipe").getAsString());
            if (level != null && id != null) {
                var holder = Recipes.byId(level, id);
                if (holder.isPresent()) {
                    RecipeHolder<?> rh = holder.get();
                    result = RecipeItems.result(rh.value(), level);
                    if (rh.value() instanceof ShapedRecipe shaped) {
                        for (int r = 0; r < shaped.getHeight(); r++) {
                            for (int c = 0; c < shaped.getWidth(); c++) {
                                cells[r * 3 + c] = shaped.getIngredients().get(r * shaped.getWidth() + c)
                                        .map(RecipeItems::stacks).orElse(new ItemStack[0]);
                            }
                        }
                    } else if (rh.value() instanceof ShapelessRecipe shapeless) {
                        var ings = shapeless.placementInfo().ingredients();
                        for (int i = 0; i < Math.min(9, ings.size()); i++) {
                            cells[i] = RecipeItems.stacks(ings.get(i));
                        }
                    }
                }
            }
        } else if (d.has("grid")) {
            var arr = d.getAsJsonArray("grid");
            for (int i = 0; i < Math.min(9, arr.size()); i++) {
                JsonElement e = arr.get(i);
                if (!e.isJsonNull() && !e.getAsString().isEmpty()) {
                    cells[i] = new ItemStack[]{BookModel.stack(e.getAsString())};
                }
            }
            result = BookModel.stack(d.get("result").getAsString());
            if (d.has("count")) {
                result.setCount(d.get("count").getAsInt());
            }
        }
        return new Grid(cells, result);
    }

    private static ItemStack parseStack(String spec) {
        int star = spec.indexOf('*');
        ItemStack s = BookModel.stack(star < 0 ? spec : spec.substring(0, star));
        if (star >= 0) {
            int n = Integer.parseInt(spec.substring(star + 1));
            // for a fluid the number is mB
            s = FluidGhostItem.is(s) ? FluidGhostItem.withAmount(s, n) : s.copyWithCount(n);
        }
        return s;
    }

    private static RitualData buildRitual(Font font, JsonObject d) {
        ItemStack defaultStation = d.has("station") ? parseStack(d.get("station").getAsString()) : ItemStack.EMPTY;
        List<RitualRow> rows = new ArrayList<>();
        if (d.has("rows")) {
            for (JsonElement re : d.getAsJsonArray("rows")) {
                rows.add(buildRitualRow(re.getAsJsonObject(), defaultStation));
            }
        } else {
            rows.add(buildRitualRow(d, defaultStation));
        }
        List<FormattedCharSequence> cond = d.has("condition")
                ? font.split(styled("§o" + translateCodes(d.get("condition").getAsString())), PAGE_W - 16)
                : List.of();
        return new RitualData(rows, cond);
    }

    private static RitualRow buildRitualRow(JsonObject d, ItemStack defaultStation) {
        List<ItemStack> inputs = new ArrayList<>();
        for (String in : BookModel.strings(d, "inputs")) {
            inputs.add(parseStack(in));
        }
        ItemStack station = d.has("station") ? parseStack(d.get("station").getAsString()) : defaultStation;
        List<ItemStack> outputs = new ArrayList<>();
        for (String out : BookModel.strings(d, "outputs")) {
            outputs.add(parseStack(out));
        }
        return new RitualRow(inputs, station, outputs);
    }

    private static TableData buildTable(Font font, JsonObject d) {
        var header = BookModel.strings(d, "header");
        JsonArray rawRows = d.has("rows") ? d.getAsJsonArray("rows") : new JsonArray();
        int cols = Math.max(1, header.size());
        int[] widths = columnWidths(d, cols);
        List<List<FormattedCharSequence>> headerCells = new ArrayList<>(header.size());
        int hl = 1;
        for (int c = 0; c < header.size(); c++) {
            List<FormattedCharSequence> ls = cellLines(font, header.get(c), widths[c] - 3, true);
            headerCells.add(ls);
            hl = Math.max(hl, ls.size());
        }
        int totalHeight = hl * LINE_H + 2;
        List<List<List<FormattedCharSequence>>> rows = new ArrayList<>(rawRows.size());
        int[] rowLines = new int[rawRows.size()];
        int idx = 0;
        for (JsonElement re : rawRows) {
            var row = re.getAsJsonArray();
            List<List<FormattedCharSequence>> cells = new ArrayList<>(cols);
            int rl = 1;
            for (int c = 0; c < cols && c < row.size(); c++) {
                List<FormattedCharSequence> ls = cellLines(font, row.get(c).getAsString(), widths[c] - 3, false);
                cells.add(ls);
                rl = Math.max(rl, ls.size());
            }
            rows.add(cells);
            rowLines[idx++] = rl;
            totalHeight += rl * LINE_H + 2;
        }
        return new TableData(widths, headerCells, hl, rows, rowLines, totalHeight);
    }

    /** Table cell text wrapped to the column width (the header in the emphasis ink). */
    private static List<FormattedCharSequence> cellLines(Font font, String text, int width, boolean bold) {
        MutableComponent c = styled(translateCodes(text));
        if (bold) {
            c = Component.empty().withStyle(s -> s.withColor(INK_EMPHASIS)).append(c);
        }
        return font.split(c, width);
    }

    private static int[] columnWidths(JsonObject d, int cols) {
        int[] widths = new int[cols];
        JsonArray wa = d.has("widths") ? d.getAsJsonArray("widths") : null;
        int fallback = (PAGE_W - 12) / cols;
        for (int i = 0; i < cols; i++) {
            widths[i] = wa != null && i < wa.size() ? wa.get(i).getAsInt() : fallback;
        }
        return widths;
    }

    private static AtlasBlueprint.Variant variantOf(JsonObject p) {
        String name = p.has("variant") ? p.get("variant").getAsString() : "full";
        return switch (name) {
            case "tower" -> AtlasBlueprint.Variant.TOWER;
            case "saturator" -> AtlasBlueprint.Variant.SATURATOR;
            case "mainframe" -> AtlasBlueprint.Variant.MAINFRAME;
            case "catalog" -> AtlasBlueprint.Variant.CATALOG;
            default -> AtlasBlueprint.Variant.FULL;
        };
    }

    private static ChecklistData buildChecklist(JsonObject p) {
        AtlasBlueprint.Variant var = variantOf(p);
        List<ChecklistRow> rows = new ArrayList<>();
        for (var entry : AtlasBlueprint.requirements(var).entrySet()) {
            ItemStack icon = new ItemStack(entry.getKey());
            rows.add(new ChecklistRow(entry.getKey(), icon, icon.getHoverName().getString(), entry.getValue()));
        }
        ItemStack optIcon = null;
        String optName = null;
        if (var == AtlasBlueprint.Variant.FULL) {
            optIcon = new ItemStack(ModBlocks.CHANNEL_EXPANDER.get());
            optName = optIcon.getHoverName().getString() + " " + Component.translatable("gui.golem_logix.book.optional").getString();
        }
        return new ChecklistData(var, rows, optIcon, optName);
    }

    private static TasksData buildTasks(Font font, JsonObject p) {
        List<TaskRow> out = new ArrayList<>();
        int h = 0;
        if (p.has("tasks")) {
            for (JsonElement t : p.getAsJsonArray("tasks")) {
                JsonObject task = t.getAsJsonObject();
                String raw = translateCodes(task.get("text").getAsString());
                List<FormattedCharSequence> pending = font.split(styled(raw), PAGE_W - 30);
                List<FormattedCharSequence> done = font.split(styled("§m" + raw), PAGE_W - 30);
                out.add(new TaskRow(task.get("id").getAsString(), pending, done));
                h += pending.size() * LINE_H + 6;
            }
        }
        return new TasksData(out, h);
    }

    private static LinksData buildLinks(JsonObject p) {
        List<LinkButton> out = new ArrayList<>();
        if (p.has("links")) {
            for (JsonElement e : p.getAsJsonArray("links")) {
                JsonObject obj = e.getAsJsonObject();
                if (obj.has("label") && obj.has("url")) {
                    out.add(new LinkButton(obj.get("label").getAsString(), obj.get("url").getAsString()));
                }
            }
        }
        int totalHeight = out.isEmpty() ? 0 : out.size() * 18 + (out.size() - 1) * 4;
        return new LinksData(out, totalHeight);
    }

    // ----------------------------------------------------------------- layout audit

    /**
     * For the developer rig: lays out all book entries of the current language (all pages, as if the secret were revealed) and
     * reports bad layout: a "widow" page with one or two wrapped lines, or graphics that left no room
     * for the text of its page.
     */
    static List<String> auditLayout(Font font) {
        List<String> out = new ArrayList<>();
        BookModel.showAll = true;
        try {
            BookModel model = BookModel.get();
            for (BookModel.Category c : model.categories) {
                for (BookModel.Entry e : c.entries) {
                    for (String pid : e.parents) {
                        if (!model.byId.containsKey(pid)) {
                            out.add(e.id + ": unknown parent entry \"" + pid + "\"");
                        }
                    }
                    for (int pIdx = 0; pIdx < e.pages.size(); pIdx++) {
                        JsonObject page = e.pages.get(pIdx);
                        for (String line : BookModel.strings(page, "text")) {
                            auditInlineLinks(model, e.id, pIdx + 1, line, out);
                        }
                        if (page.has("condition")) {
                            auditInlineLinks(model, e.id, pIdx + 1, page.get("condition").getAsString(), out);
                        }
                    }
                    List<View> views = buildViews(font, e);
                    for (int i = 0; i < views.size(); i++) {
                        View v = views.get(i);
                        boolean continuation = i > 0 && v.data() == views.get(i - 1).data() && !v.data().entrySet().isEmpty();
                        String which = auditName(v.data());
                        if (!continuation && v.kind() == Kind.TABLE) {
                            out.addAll(auditTable(font, e.id, v.data(), v.hh()));
                        }
                        if (!continuation && v.kind() == Kind.RITUAL) {
                            out.addAll(auditRitual(e.id, i + 1, (RitualData) v.extra()));
                        }
                        boolean prevMovedAllText = continuation && views.get(i - 1).lines().isEmpty()
                                && (views.get(i - 1).kind() == Kind.CHECKLIST || views.get(i - 1).kind() == Kind.IMAGE);
                        int visualRows = countRows(v.lines());
                        if (continuation && !prevMovedAllText && visualRows <= 2) {
                            out.add(e.id + " page " + (i + 1) + " " + which + ": only " + visualRows + " line(s) carried over");
                        }
                        if (!v.lines().isEmpty()) {
                            for (Line l : v.lines()) {
                                if ((l.lore() == 1 || l.lore() == 3) && l.x() + font.width(l.seq()) > PAGE_W - 6) {
                                    out.add(e.id + " page " + (i + 1) + " " + which + ": lore header width "
                                            + (l.x() + font.width(l.seq())) + " exceeds " + (PAGE_W - 6));
                                }
                            }
                            Line last = v.lines().get(v.lines().size() - 1);
                            if (last.lore() == 1 || last.lore() == 3) {
                                out.add(e.id + " page " + (i + 1) + " " + which + ": orphaned lore header at bottom of page");
                            }
                            int bottomY = last.y() + LINE_H + (last.lore() != 0 ? 2 : 0);
                            if (bottomY > PAGE_H - 14) {
                                out.add(e.id + " page " + (i + 1) + " " + which + ": bottom " + bottomY + " exceeds " + (PAGE_H - 14));
                            }
                        }
                        // the array's material list takes a whole page, and tall images with < 2 lines of room move multi-line captions cleanly to the next page
                        int imageTextStart = v.kind() == Kind.IMAGE ? textStartY(v.kind(), v.hh(), v.extra()) : 0;
                        boolean fullImageCaptionMoved = v.kind() == Kind.IMAGE
                                && imageTextStart <= PAGE_H - 14
                                && imageTextStart + 2 * LINE_H > PAGE_H - 14;
                        if (!continuation && v.kind() != Kind.CHECKLIST && !fullImageCaptionMoved
                                && v.lines().isEmpty() && !BookModel.strings(v.data(), "text").isEmpty()) {
                            out.add(e.id + " page " + (i + 1) + " " + which + ": no room for text after the picture");
                        }
                    }
                }
            }
        } finally {
            BookModel.showAll = false;
        }
        return out;
    }

    private static void auditInlineLinks(BookModel model, String entryId, int pageNo, String text, List<String> out) {
        for (BookInlineLinks.Span span : BookInlineLinks.split(text)) {
            String target = span.linkTarget();
            if (target == null || target.startsWith("https://") || target.startsWith("http://")) {
                continue;
            }
            if (!model.byId.containsKey(target)) {
                out.add(entryId + " page " + pageNo + ": broken inline link target \"" + target + "\"");
            }
        }
    }

    /**
     * For layout checks: the whole table fits on the page, the columns are not wider than the page, and every word fits its column
     * (otherwise wrapping would cut it in the middle).
     */
    private static List<String> auditTable(Font font, String id, JsonObject d, int hh) {
        List<String> out = new ArrayList<>();
        var header = BookModel.strings(d, "header");
        int cols = Math.max(1, header.size());
        int[] widths = columnWidths(d, cols);
        int total = 0;
        for (int w : widths) {
            total += w;
        }
        if (total > PAGE_W - 12) {
            out.add(id + " table: columns " + total + " px are wider than the page " + (PAGE_W - 12));
        }
        int bottom = hh + 4 + buildTable(font, d).totalHeight();
        if (bottom > PAGE_H - 14) {
            out.add(id + " table: " + bottom + " px tall, the page has " + (PAGE_H - 14));
        }
        List<String[]> cells = new ArrayList<>();
        for (int c = 0; c < header.size(); c++) {
            cells.add(new String[]{header.get(c), "B", Integer.toString(c)});
        }
        if (d.has("rows")) {
            for (JsonElement re : d.getAsJsonArray("rows")) {
                var row = re.getAsJsonArray();
                for (int c = 0; c < cols && c < row.size(); c++) {
                    cells.add(new String[]{row.get(c).getAsString(), "", Integer.toString(c)});
                }
            }
        }
        for (String[] cell : cells) {
            int w = widths[Integer.parseInt(cell[2])] - 3;
            for (String word : translateCodes(cell[0]).split("\\s+")) {
                MutableComponent wc = styled(word);
                int ww = font.width(wc);
                if (ww > w) {
                    out.add(id + " table word \"" + word + "\" (" + ww + " px) is wider than its column (" + w + " px)");
                }
            }
        }
        return out;
    }

    private static List<String> auditRitual(String id, int pageNo, RitualData r) {
        List<String> out = new ArrayList<>();
        int maxW = PAGE_W - 12;
        for (int idx = 0; idx < r.rows().size(); idx++) {
            RitualRow row = r.rows().get(idx);
            if (!ritualRowWraps(row)) {
                continue;
            }
            int w1 = row.inputs().size() * 18;
            int w2 = (row.station().isEmpty() ? 0 : 30) + 24 + row.outputs().size() * 18;
            if (w1 > maxW || w2 > maxW) {
                out.add(id + " page " + pageNo + " ritual row " + (idx + 1) + ": wrapped width (" + w1 + "/" + w2 + ") exceeds " + maxW);
            }
        }
        return out;
    }

    /** A page for the report: type, title or recipe, and the start of the text. */
    private static String auditName(JsonObject p) {
        String type = p.has("type") ? p.get("type").getAsString() : "?";
        String name = p.has("title") ? p.get("title").getAsString() : p.has("recipe") ? p.get("recipe").getAsString() : "";
        List<String> text = BookModel.strings(p, "text");
        String start = text.isEmpty() ? "" : text.get(0);
        return "[" + type + (name.isEmpty() ? "" : " \"" + name + "\"") + " / " + (start.length() > 40 ? start.substring(0, 40) + "…" : start) + "]";
    }
}
