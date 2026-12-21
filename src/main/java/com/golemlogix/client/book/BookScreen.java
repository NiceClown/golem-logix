package com.golemlogix.client.book;

import com.golemlogix.client.GolemGui;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.golemlogix.client.book.BookLayout.H;
import static com.golemlogix.client.book.BookLayout.W;

/**
 * Guide book in two modes: the constellation map (a dark starry blueprint with nodes and dependency links) and an
 * open article (parchment spread: text, recipes, rituals, illustrations, schematic). Section tabs sit on the left;
 * on the map there is search across all entries, dragging and zoom.
 *
 * Page pagination and layout audit live in {@link BookLayout}; spread rendering in {@link BookPageRenderer};
 * constellation map state and rendering in {@link BookMapView}.
 */
public class BookScreen extends Screen {
    private static final int TAB_STEP = 25;
    private static final int TAB_TOP = 15;
    private static final int[][] CORNERS = {{-6, -6}, {W - 12, -6}, {-6, H - 12}, {W - 12, H - 12}};
    /** The CurseForge page the first-open message on this 1.21.1 build points to. */
    private static final String FEEDBACK_URL = "https://www.curseforge.com/minecraft/mc-mods/golem-logix";
    /** Kept in the reading progress file once the feedback message was shown (no entry has this id). */
    private static final String FEEDBACK_SHOWN = "~backport_feedback";

    /** Last place opened in the book (section, entry, spread): persists across reopenings and restarts. */
    private static String[] lastState = null;

    private record HistoryItem(BookModel.Entry entry, int spread) {
    }

    private final BookModel book = BookModel.get();
    private final BookMapView mapView = new BookMapView(book);
    private final BookPageRenderer pageRenderer = new BookPageRenderer();
    private final Set<String> visited = new HashSet<>();
    private final List<Integer> leftTabs = new ArrayList<>();
    private final List<Integer> rightTabs = new ArrayList<>();
    private final Deque<HistoryItem> history = new ArrayDeque<>();

    private int categoryIndex = 0;
    private BookModel.Entry openEntry = null;
    private List<BookLayout.View> views = new ArrayList<>();
    private int spread = 0;

    private EditBox search;
    // transformation of "book" coordinates into screen coordinates
    private float k = 1f;
    private int ox, oy;
    private Component tabHoverText = null;
    private final boolean devShowAll;

    public BookScreen() {
        this(false);
    }

    private BookScreen(boolean devShowAll) {
        super(Component.translatable("item.golem_logix.guide_book"));
        this.devShowAll = devShowAll;
        loadVisited();
        greetOnce();
        boolean prev = BookModel.showAll;
        if (devShowAll) {
            BookModel.showAll = true;
        }
        try {
            restoreState();
        } finally {
            BookModel.showAll = prev;
        }
    }

    /** For the developer screenshot rig: opens an entry/spread directly (revealing hidden or mod-conditional pages if needed). */
    public static BookScreen openForDevShots(int category, String entryId, int spread) {
        BookModel model = BookModel.get();
        String id = entryId == null ? "" : entryId;
        lastState = new String[]{Integer.toString(category), id, Integer.toString(spread)};
        BookModel.Entry e = id.isEmpty() ? null : model.byId.get(id);
        boolean forceReveal = e != null && (!e.visible() || e.pages.stream().anyMatch(p -> p.has("when")));
        return new BookScreen(forceReveal);
    }

    static MutableComponent styled(String s) {
        return BookLayout.styled(s);
    }

    /** For the developer rig: checks pagination and table fit for every entry in the current language. */
    public static List<String> auditLayout() {
        return BookLayout.auditLayout(Minecraft.getInstance().font);
    }

    /** The book opened right at an entry (a click on the secret knowledge message); an unknown entry opens the map. */
    public static BookScreen openAt(String entryId) {
        BookModel model = BookModel.get();
        BookModel.Entry e = model.byId.get(entryId);
        if (e != null && e.visible()) {
            lastState = new String[]{Integer.toString(model.categories.indexOf(e.category)), entryId, "0"};
        } else {
            lastState = new String[]{"0", "", "0"};
        }
        return new BookScreen();
    }

    // ---------------------------------------------- last opened page & reading progress

    private Path stateFile() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("golem_logix_book_state.txt");
    }

    /** Recalls the section, entry and spread where the player closed the book (from memory or from a file). */
    private void restoreState() {
        String[] saved = lastState;
        if (saved == null) {
            try {
                Path p = stateFile();
                if (Files.exists(p)) {
                    List<String> lines = Files.readAllLines(p);
                    if (lines.size() >= 3) {
                        saved = new String[]{lines.get(0), lines.get(1), lines.get(2)};
                    }
                }
            } catch (IOException ignored) {
            }
        }
        if (saved == null || book.categories.isEmpty()) {
            return;
        }
        try {
            categoryIndex = Mth.clamp(Integer.parseInt(saved[0].trim()), 0, book.categories.size() - 1);
            BookModel.Entry e = saved[1].isBlank() ? null : book.byId.get(saved[1].trim());
            if (e != null && e.visible()) {
                openEntry = e;
                categoryIndex = book.categories.indexOf(e.category);
                spread = Math.max(0, Integer.parseInt(saved[2].trim()));
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private void saveState() {
        lastState = new String[]{Integer.toString(categoryIndex), openEntry == null ? "" : openEntry.id, Integer.toString(spread)};
        try {
            Files.writeString(stateFile(), String.join("\n", lastState));
        } catch (IOException ignored) {
        }
    }

    @Override
    public void removed() {
        saveState();
        super.removed();
    }

    private Path progressFile() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("golem_logix_book.txt");
    }

    private void loadVisited() {
        try {
            Path p = progressFile();
            if (Files.exists(p)) {
                visited.addAll(Files.readAllLines(p));
            }
        } catch (IOException ignored) {
        }
    }

    private void markVisited(String id) {
        if (visited.add(id)) {
            try {
                Files.writeString(progressFile(), String.join("\n", visited));
            } catch (IOException ignored) {
            }
        }
    }

    /** The first time the book is opened on this installation: one chat message asking for feedback on the 1.21.1 build. */
    private void greetOnce() {
        Minecraft mc = Minecraft.getInstance();
        if (visited.contains(FEEDBACK_SHOWN) || mc.player == null) {
            return;
        }
        Component link = Component.translatable("message.golem_logix.backport_feedback.link").withStyle(style -> style
                .withColor(ChatFormatting.GOLD).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, FEEDBACK_URL))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(FEEDBACK_URL))));
        mc.player.displayClientMessage(Component.translatable("message.golem_logix.backport_feedback", link), false);
        markVisited(FEEDBACK_SHOWN);
    }

    private BookModel.Category category() {
        if (book.categories.isEmpty()) {
            return null;
        }
        categoryIndex = Mth.clamp(categoryIndex, 0, book.categories.size() - 1);
        BookModel.Category c = book.categories.get(categoryIndex);
        if (!c.visible()) {
            for (int i = 0; i < book.categories.size(); i++) {
                if (book.categories.get(i).visible()) {
                    categoryIndex = i;
                    return book.categories.get(i);
                }
            }
            categoryIndex = 0;
            c = book.categories.get(0);
        }
        return c;
    }

    // ----------------------------------------------------------------- lifecycle

    @Override
    protected void init() {
        // Reserve symmetric space for left (internal) and right (integration) bookmark tabs plus brass corners.
        k = BookColumnLayout.bookScale(width, height, W, H);
        ox = Math.round((width - W * k) / 2f);
        oy = Math.round((height - H * k) / 2f);
        String oldSearch = search != null ? search.getValue() : "";
        int searchX = Math.round(ox + (W - 126) * k);
        int searchCenterY = Math.round(oy + 14 * k);
        int searchW = Math.max(48, Math.round(106 * k));
        search = new EditBox(font, searchX, searchCenterY - 4, searchW, 10,
                Component.translatable("gui.golem_logix.search"));
        search.setBordered(false);
        search.setMaxLength(40);
        search.setTextColor(0xFFE8D8B0);
        search.setHint(Component.translatable("gui.golem_logix.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(oldSearch);
        search.setResponder(s -> mapView.invalidateSearch());
        mapView.invalidateSearch();
        addWidget(search);
        syncSearchVisibility();
        if (openEntry != null) {
            boolean prev = BookModel.showAll;
            if (devShowAll) {
                BookModel.showAll = true;
            }
            try {
                views = BookLayout.buildViews(font, openEntry);
            } finally {
                BookModel.showAll = prev;
            }
            spread = Mth.clamp(spread, 0, spreads() - 1);
        }
    }

    private void syncSearchVisibility() {
        if (search != null) {
            boolean mapMode = openEntry == null;
            search.visible = mapMode;
            search.active = mapMode;
            if (!mapMode) {
                search.setFocused(false);
            }
        }
    }

    private void open(BookModel.Entry entry) {
        open(entry, false);
    }

    private void open(BookModel.Entry entry, boolean pushHistory) {
        if (pushHistory && openEntry != null && openEntry != entry) {
            history.push(new HistoryItem(openEntry, spread));
        } else if (!pushHistory) {
            history.clear();
        }
        categoryIndex = book.categories.indexOf(entry.category);
        openEntry = entry;
        views = BookLayout.buildViews(font, entry);
        spread = 0;
        markVisited(entry.id);
        if (search != null) {
            search.setValue("");
        }
        mapView.invalidateSearch();
        syncSearchVisibility();
    }

    private void goBack() {
        if (!history.isEmpty()) {
            HistoryItem prev = history.pop();
            categoryIndex = book.categories.indexOf(prev.entry().category);
            openEntry = prev.entry();
            views = BookLayout.buildViews(font, prev.entry());
            spread = Mth.clamp(prev.spread(), 0, spreads() - 1);
            syncSearchVisibility();
            return;
        }
        closeEntry();
    }

    private void closeEntry() {
        history.clear();
        openEntry = null;
        views = new ArrayList<>();
        mapView.invalidateSearch();
        syncSearchVisibility();
    }

    private void openExternalLink(String url) {
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            ConfirmLinkScreen.confirmLinkNow(this, url);
        }
    }

    private void openInlineTarget(String target) {
        if (target == null || target.isEmpty()) {
            return;
        }
        if (target.startsWith("https://") || target.startsWith("http://")) {
            openExternalLink(target);
            return;
        }
        BookModel.Entry e = book.byId.get(target);
        if (e != null && e.visible()) {
            open(e, true);
        }
    }

    private String inlineTargetTitle(String target) {
        BookModel.Entry e = book.byId.get(target);
        return e != null ? e.title : target;
    }

    private int spreads() {
        return Math.max(1, views.size() / 2);
    }

    private String searchQuery() {
        return search == null ? "" : search.getValue();
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g, mouseX, mouseY, partial);
        pageRenderer.resetHover();
        tabHoverText = null;
        double bx = (mouseX - ox) / k, by = (mouseY - oy) / k;

        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(k, k, 1f);

        // the bookmark tabs before the binding: the cover lies over their spines, not the other way round
        drawTabs(g, (int) bx, (int) by);
        drawCover(g);
        if (openEntry == null) {
            mapView.drawMap(g, font, book, category(), categoryIndex, visited, searchQuery(), ox, oy, k, (int) bx, (int) by, partial);
        } else {
            pageRenderer.drawArticle(g, font, views, spread, spreads(), !history.isEmpty(), (int) bx, (int) by, this::onClose,
                    this::openExternalLink, this::openInlineTarget, this::inlineTargetTitle);
        }
        drawCorners(g);
        g.pose().popPose();

        if (openEntry == null && search != null) {
            int fx = search.getX() - 4;
            int fy = search.getY() - 3;
            int fw = search.getWidth() + 8;
            int fh = Math.max(15, Math.round(16 * k));
            g.fill(fx, fy, fx + fw, fy + fh, 0xFF1A0F08);
            g.fill(fx + 1, fy + 1, fx + fw - 1, fy + fh - 1, 0xFF0B1620);
            search.render(g, mouseX, mouseY, partial);
        }
        ItemStack hoverStack = pageRenderer.hoverStack();
        Component hoverText = tabHoverText != null ? tabHoverText : pageRenderer.hoverText();
        int tipX = Mth.clamp(mouseX, 4, Math.max(4, width - 4));
        int tipY = Mth.clamp(mouseY, 4, Math.max(4, height - 4));
        if (!hoverStack.isEmpty()) {
            g.renderTooltip(font, hoverStack, tipX, tipY);
        } else if (hoverText != null) {
            GolemGui.tooltip(g, font, hoverText, tipX, tipY);
        } else if (openEntry == null && mapView.hoverTip() != null) {
            GolemGui.tooltip(g, font, mapView.hoverTip(), tipX, tipY);
        }
    }

    private static void drawCover(GuiGraphics g) {
        // leather binding
        g.fill(-6, -6, W + 6, H + 6, 0xFF1A0F08);
        g.fill(-4, -4, W + 4, H + 4, 0xFF4A2E1A);
        g.fill(-3, -3, W + 3, H + 3, 0xFF5E3B22);
        g.fill(0, 0, W, H, 0xFF3A2314);
    }

    /** Brass corners of the binding, on top of all content so the interface does not overlap the cover. */
    private static void drawCorners(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        for (int[] c : CORNERS) {
            g.fill(c[0], c[1], c[0] + 18, c[1] + 18, GolemGui.BRASS_DARK);
            g.fill(c[0] + 1, c[1] + 1, c[0] + 17, c[1] + 17, GolemGui.BRASS);
            g.fill(c[0] + 5, c[1] + 5, c[0] + 13, c[1] + 13, GolemGui.BRASS_DARK);
            g.fill(c[0] + 7, c[1] + 7, c[0] + 11, c[1] + 11, GolemGui.CYAN);
        }
        g.pose().popPose();
    }

    /** Refreshes the reusable lists of visible left (internal) and right (integration) section indices without allocating. */
    private void refreshTabs() {
        leftTabs.clear();
        rightTabs.clear();
        for (int i = 0; i < book.categories.size(); i++) {
            BookModel.Category c = book.categories.get(i);
            if (c.visible()) {
                if (c.rightSide) {
                    rightTabs.add(i);
                } else {
                    leftTabs.add(i);
                }
            }
        }
    }

    /** Whether the section has visible but not yet read entries. */
    private boolean hasUnread(BookModel.Category c) {
        for (BookModel.Entry e : c.entries) {
            if (e.visible() && !visited.contains(e.id)) {
                return true;
            }
        }
        return false;
    }

    /** Tab spacing: all bookmarks fit between the brass corners of the binding. */
    private static int tabStep(int count) {
        return Math.max(18, Math.min(TAB_STEP, (H - 2 * TAB_TOP) / Math.max(1, count)));
    }

    /** Outer tip X of a left bookmark tab: selected tabs stick out further from the binding. */
    private int leftTabX(int i) {
        return i == categoryIndex ? -34 : -30;
    }

    /** Outer tip X of a right bookmark tab: mirrored geometry sticking out of the right edge. */
    private int rightTabOuterX(int i) {
        return i == categoryIndex ? W + 34 : W + 30;
    }

    private void drawTabs(GuiGraphics g, int mx, int my) {
        refreshTabs();
        long time = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0;

        // Left column: internal Golem Logix mechanics
        int leftStep = tabStep(leftTabs.size()), leftH = leftStep - 1;
        for (int j = 0; j < leftTabs.size(); j++) {
            int i = leftTabs.get(j);
            BookModel.Category c = book.categories.get(i);
            boolean active = i == categoryIndex;
            int x = leftTabX(i);
            int y = TAB_TOP + j * leftStep;
            boolean hover = mx >= x && mx < -6 && my >= y && my < y + leftH;
            int border = active ? GolemGui.BRASS_L : (hover ? GolemGui.BRASS_L : GolemGui.BRASS_DARK);
            // the bookmark goes under the binding (the cover is drawn over its right edge)
            g.fill(x, y, 2, y + leftH, 0xFF1A0F08);
            g.fill(x + 1, y + 1, 2, y + leftH - 1, border);
            if (active) {
                g.fill(x + 1, y + 2, x + 2, y + leftH - 2, GolemGui.CYAN);
            }
            g.fill(x + 3, y + 3, 2, y + leftH - 3, active ? 0xFF1E303D : 0xFF16222B);
            g.fill(x + 3, y + 3, x + 5, y + leftH - 3, c.color);
            g.renderItem(c.icon, x + 7, y + (leftH - 16) / 2);
            if (hasUnread(c)) {
                int a = (int) (140 + 115 * Math.sin(time * 0.2 + j));
                g.fill(x + 20, y + 3, x + 24, y + 7, (Math.max(0, Math.min(255, a)) << 24) | 0x38D9D6);
            }
            if (hover) {
                tabHoverText = Component.literal(c.title);
            }
        }

        // Right column: installed mod integrations (mirrored brass-and-walnut bookmark geometry)
        int rightStep = tabStep(rightTabs.size()), rightH = rightStep - 1;
        for (int j = 0; j < rightTabs.size(); j++) {
            int i = rightTabs.get(j);
            BookModel.Category c = book.categories.get(i);
            boolean active = i == categoryIndex;
            int x2 = rightTabOuterX(i);
            int y = TAB_TOP + j * rightStep;
            boolean hover = mx >= W + 6 && mx < x2 && my >= y && my < y + rightH;
            int border = active ? GolemGui.BRASS_L : (hover ? GolemGui.BRASS_L : GolemGui.BRASS_DARK);
            // the bookmark tucks under the right edge of the leather binding
            g.fill(W - 2, y, x2, y + rightH, 0xFF1A0F08);
            g.fill(W - 2, y + 1, x2 - 1, y + rightH - 1, border);
            if (active) {
                g.fill(x2 - 2, y + 2, x2 - 1, y + rightH - 2, GolemGui.CYAN);
            }
            g.fill(W - 2, y + 3, x2 - 3, y + rightH - 3, active ? 0xFF1E303D : 0xFF16222B);
            g.fill(x2 - 5, y + 3, x2 - 3, y + rightH - 3, c.color);
            g.renderItem(c.icon, x2 - 23, y + (rightH - 16) / 2);
            if (hasUnread(c)) {
                int a = (int) (140 + 115 * Math.sin(time * 0.2 + j + 3.0));
                g.fill(x2 - 24, y + 3, x2 - 20, y + 7, (Math.max(0, Math.min(255, a)) << 24) | 0x38D9D6);
            }
            if (hover) {
                tabHoverText = Component.literal(c.title);
            }
        }
    }

    // ----------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double bx = (mouseX - ox) / k, by = (mouseY - oy) / k;

        // section tabs (left = internal mechanics, right = mod integrations)
        if (button == 0) {
            refreshTabs();
            int leftStep = tabStep(leftTabs.size());
            for (int j = 0; j < leftTabs.size(); j++) {
                int i = leftTabs.get(j);
                int x = leftTabX(i), y = TAB_TOP + j * leftStep;
                if (bx >= x && bx < -6 && by >= y && by < y + leftStep - 1) {
                    categoryIndex = i;
                    closeEntry();
                    return true;
                }
            }
            int rightStep = tabStep(rightTabs.size());
            for (int j = 0; j < rightTabs.size(); j++) {
                int i = rightTabs.get(j);
                int x2 = rightTabOuterX(i), y = TAB_TOP + j * rightStep;
                if (bx >= W + 6 && bx < x2 && by >= y && by < y + rightStep - 1) {
                    categoryIndex = i;
                    closeEntry();
                    return true;
                }
            }
        }
        if (openEntry != null) {
            return (button == 0 && pageRenderer.clickArticle(bx, by, spread, spreads(), !history.isEmpty(),
                    s -> spread = s, this::goBack, this::closeEntry))
                    || super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && mapView.clickSearchResults(book, searchQuery(), bx, by, this::open)) {
            return true;
        }
        if (button == 0 && mapView.clickNoMagicBanner(book, bx, by, this::open)) {
            return true;
        }
        if (button == 0 && mapView.clickZoomReset(book, categoryIndex, bx, by)) {
            return true;
        }

        // a right-click on the search field clears it
        if (search != null) {
            if (button == 1 && search.isMouseOver(mouseX, mouseY)) {
                search.setValue("");
                setFocused(search);
                return true;
            }
            if (search.mouseClicked(mouseX, mouseY, button)) {
                setFocused(search);
                return true;
            }
            search.setFocused(false);
        }

        if (button == 0 && mapView.startDrag(book.categories.size(), bx, by)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (openEntry == null && mapView.mouseDragged(categoryIndex, book.categories.size(), k, dx, dy)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        double bx = (mouseX - ox) / k, by = (mouseY - oy) / k;
        BookModel.Category cat = openEntry == null ? category() : null;
        if (mapView.mouseReleased(cat, categoryIndex, bx, by, this::open)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (openEntry == null) {
            double bx = (mouseX - ox) / k, by = (mouseY - oy) / k;
            if (mapView.mouseScrolled(categoryIndex, book.categories.size(), bx, by, scrollY)) {
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (scrollY < 0 && spread < spreads() - 1) {
            spread++;
        } else if (scrollY > 0 && spread > 0) {
            spread--;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (openEntry != null) {
                goBack();
                return true;
            }
            if (search != null && search.isFocused() && !search.getValue().isEmpty()) {
                search.setValue("");
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }
        if (openEntry != null) {
            if ((key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) && spread < spreads() - 1) {
                spread++;
                return true;
            }
            if ((key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) && spread > 0) {
                spread--;
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                goBack();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }
        if (search != null && search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                List<BookModel.Entry> r = mapView.searchResults(book, searchQuery());
                if (!r.isEmpty()) {
                    open(r.get(0));
                }
                return true;
            }
            search.keyPressed(key, scan, mods);
            return true;
        }
        if (search != null && (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_SLASH)) {
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (openEntry == null && search != null && search.isFocused()) {
            return search.charTyped(c, mods);
        }
        return super.charTyped(c, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xB0000000);
    }
}
