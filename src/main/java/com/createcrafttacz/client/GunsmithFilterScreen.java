package com.createcrafttacz.client;

import com.createcrafttacz.filter.GunsmithFilterMenu;
import com.createcrafttacz.network.FilterPackets;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.simibubi.create.content.logistics.filter.AbstractFilterScreen;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Create's list filter screen, already filled with every TaCZ item. A click switches an item between disabled (red
 * outline) and enabled (green outline).
 * <p>
 * The background is the list filter texture cut into strips. Between them there is room for a toolbar and for more than
 * two rows of items, everything else keeps its place.
 */
public class GunsmithFilterScreen extends AbstractFilterScreen<GunsmithFilterMenu> {
    private static final int SLOT = 18;
    private static final int COLUMNS = 9;
    private static final int LIST_FILTER_ROWS = 2;
    private static final int MAX_ROWS = 8;
    private static final int TOOLBAR_Y = 19;
    private static final int TOOLBAR_HEIGHT = 18;
    private static final int SCREEN_MARGIN = 4;

    private static final int GRID_X = 22;
    private static final int GRID_BOTTOM = 60;
    private static final int SEARCH_END = 184;
    private static final int SCROLLBAR_X = 190;
    private static final int SCROLLBAR_WIDTH = 6;

    private static final int RED = 0xFFE5322D;
    private static final int GREEN = 0xFF2FD14A;

    private record Tile(TaczEntry entry, ItemStack stack, String searchText) {
    }

    private enum Category {
        ALL("all", TaczKind.values()),
        GUNS("guns", TaczKind.GUN),
        ATTACHMENTS("attachments", TaczKind.ATTACHMENT),
        AMMO("ammo", TaczKind.AMMO),
        EQUIPMENT("equipment", TaczKind.MELEE, TaczKind.THROWABLE, TaczKind.CONSUMABLE);

        private final String name;
        private final List<TaczKind> kinds;

        Category(String name, TaczKind... kinds) {
            this.name = name;
            this.kinds = List.of(kinds);
        }

        private boolean contains(Tile tile) {
            return kinds.contains(tile.entry.kind());
        }
    }

    private final List<Tile> tiles;
    /** Without the categories that nothing belongs to, because only an add-on of TaCZ has equipment. */
    private final List<Category> categories;
    private final Map<Category, IconButton> categoryButtons = new EnumMap<>(Category.class);
    private List<Tile> shownTiles = List.of();
    private Category category = Category.ALL;
    private String search = "";
    private int rows = LIST_FILTER_ROWS;
    private int slotOffset;
    private double scroll;
    private boolean draggingScrollbar;

    private EditBox searchBox;
    private IconButton denyList;
    private IconButton allowList;
    private IconButton respectData;
    private IconButton ignoreData;

    public GunsmithFilterScreen(GunsmithFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, AllGuiTextures.FILTER);
        tiles = TaczCatalog.entries().stream().map(entry -> {
            ItemStack stack = entry.createStack(null);
            String searchText = (stack.getHoverName().getString() + " " + entry.id()).toLowerCase(Locale.ROOT);
            return new Tile(entry, stack, searchText);
        }).sorted(Comparator.comparing(tile -> !menu.isEnabled(tile.entry))).toList(); // What is already on comes first
        categories = Arrays.stream(Category.values()).filter(category -> tiles.stream().anyMatch(category::contains)).toList();
    }

    @Override
    protected void init() {
        int listFilterHeight = background.getHeight() + 4 + AllGuiTextures.PLAYER_INVENTORY.getHeight();
        int spareHeight = height - listFilterHeight - TOOLBAR_HEIGHT - 2 * SCREEN_MARGIN;
        rows = Mth.clamp(LIST_FILTER_ROWS + spareHeight / SLOT, LIST_FILTER_ROWS, MAX_ROWS);
        setWindowOffset(-11, addedHeight() / 2);
        super.init();
        // Create has laid out a normal list filter. Make the window taller and keep its lower part where it is.
        topPos -= addedHeight();
        imageHeight += addedHeight();
        menu.slots.forEach(slot -> slot.y += addedHeight() - slotOffset);
        slotOffset = addedHeight();

        denyList = modeButton(18, AllIcons.I_BLACKLIST, "gui.filter.deny_list", () -> setMode(true, menu.respectsData()));
        allowList = modeButton(36, AllIcons.I_WHITELIST, "gui.filter.allow_list", () -> setMode(false, menu.respectsData()));
        respectData = modeButton(60, AllIcons.I_RESPECT_NBT, "gui.filter.respect_data", () -> setMode(menu.isDenyList(), true));
        ignoreData = modeButton(78, AllIcons.I_IGNORE_NBT, "gui.filter.ignore_data", () -> setMode(menu.isDenyList(), false));
        handleIndicators();

        int toolbarY = topPos + TOOLBAR_Y;
        for (Category tab : categories) {
            ItemStack icon = tab == Category.ALL ? menu.contentHolder
                    : tiles.stream().filter(tab::contains).findFirst().map(Tile::stack).orElse(ItemStack.EMPTY);
            IconButton button = new IconButton(leftPos + GRID_X + categories.indexOf(tab) * SLOT, toolbarY,
                    (graphics, x, y) -> graphics.renderItem(icon, x, y));
            button.withCallback(() -> {
                category = tab;
                updateShownTiles();
            });
            button.setToolTip(Component.translatable("create_craft_tacz.gui.category." + tab.name));
            categoryButtons.put(tab, button);
            addRenderableWidget(button);
        }

        searchBox = new EditBox(font, leftPos + searchX() + 5, toolbarY + 5, SEARCH_END - searchX() - 10, 9,
                Component.translatable("create_craft_tacz.gui.search"));
        searchBox.setBordered(false);
        searchBox.setTextColor(0xF3EBDE);
        searchBox.setHint(Component.translatable("create_craft_tacz.gui.search").withStyle(ChatFormatting.ITALIC));
        searchBox.setValue(search);
        searchBox.setResponder(text -> {
            search = text;
            updateShownTiles();
        });
        addRenderableWidget(searchBox);
        updateShownTiles();
    }

    private IconButton modeButton(int x, AllIcons icon, String name, Runnable action) {
        IconButton button = new IconButton(leftPos + x, lowerPartTop() + 75, icon);
        button.withCallback(action);
        button.setToolTip(CreateLang.translateDirect(name));
        addRenderableWidget(button);
        return button;
    }

    private void setMode(boolean denyList, boolean respectData) {
        menu.setMode(denyList, respectData);
        PacketDistributor.sendToServer(new FilterPackets.SetMode(denyList, respectData));
    }

    private void updateShownTiles() {
        String[] words = search.toLowerCase(Locale.ROOT).trim().split("\\s+");
        shownTiles = tiles.stream()
                .filter(category::contains)
                .filter(tile -> Arrays.stream(words).allMatch(tile.searchText::contains))
                .toList();
        scroll = 0;
        categoryButtons.forEach((tab, button) -> button.green = tab == category);
    }

    // ------------------------------------------------------------------------------------------------- positions

    /** How much taller than Create's list filter the window is. */
    private int addedHeight() {
        return TOOLBAR_HEIGHT + (rows - LIST_FILTER_ROWS) * SLOT;
    }

    /** Where the window of a normal list filter would start. Its buttons and the player inventory are placed from here. */
    private int lowerPartTop() {
        return topPos + addedHeight();
    }

    private int gridTop() {
        return lowerPartTop() + GRID_BOTTOM - rows * SLOT;
    }

    /** The search field takes the room next to the categories. */
    private int searchX() {
        return GRID_X + categories.size() * SLOT + 4;
    }

    private int maxScroll() {
        return Math.max(0, Mth.positiveCeilDiv(shownTiles.size(), COLUMNS) - rows);
    }

    /** Touchpads scroll in small steps, the list moves in whole rows. */
    private int scrolledRows() {
        return (int) Math.round(scroll);
    }

    private int indexAt(double mouseX, double mouseY) {
        int column = Mth.floor((mouseX - leftPos - GRID_X) / SLOT);
        int row = Mth.floor((mouseY - gridTop()) / SLOT);
        int index = (scrolledRows() + row) * COLUMNS + column;
        return column >= 0 && column < COLUMNS && row >= 0 && row < rows && index < shownTiles.size() ? index : -1;
    }

    /** The item below the mouse, so that recipe viewers can look it up. */
    public ItemStack itemAt(double mouseX, double mouseY) {
        int index = indexAt(mouseX, mouseY);
        return index < 0 ? ItemStack.EMPTY : shownTiles.get(index).stack;
    }

    public Rect2i slotAreaAt(double mouseX, double mouseY) {
        int column = Mth.floor((mouseX - leftPos - GRID_X) / SLOT);
        int row = Mth.floor((mouseY - gridTop()) / SLOT);
        return new Rect2i(leftPos + GRID_X + column * SLOT + 1, gridTop() + row * SLOT + 1, 16, 16);
    }

    // ------------------------------------------------------------------------------------------------- drawing

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        renderPlayerInventory(graphics, getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth()),
                lowerPartTop() + background.getHeight() + 4);

        int y = blitStrip(graphics, topPos, 0, 22);
        for (int i = 0; i < TOOLBAR_HEIGHT; i += 6) {
            y = blitStrip(graphics, y, 16, 6);
        }
        y = blitStrip(graphics, y, 22, 2);
        for (int row = 0; row < rows; row++) {
            y = blitStrip(graphics, y, 24, SLOT);
        }
        blitStrip(graphics, y, GRID_BOTTOM, background.getHeight() - GRID_BOTTOM);

        graphics.drawString(font, title, leftPos + (background.getWidth() - 8 - font.width(title)) / 2, topPos + 4,
                getTitleColor(), false);
        String count = menu.enabledCount() + "/" + tiles.size();
        graphics.drawString(font, count, leftPos + 124 - font.width(count) / 2, lowerPartTop() + 80, getTitleColor(), false);
        GuiGameElement.of(menu.contentHolder)
                .<GuiGameElement.GuiRenderBuilder>at(leftPos + background.getWidth() + 8, lowerPartTop() + background.getHeight() - 52, -200)
                .scale(4)
                .render(graphics);

        renderSearchField(graphics, leftPos + searchX(), topPos + TOOLBAR_Y, SEARCH_END - searchX());
        renderScrollbar(graphics);
        renderTiles(graphics, mouseX, mouseY);
    }

    /** Draws one horizontal strip of the list filter texture and returns where the next one goes. */
    private int blitStrip(GuiGraphics graphics, int y, int textureY, int stripHeight) {
        graphics.blit(background.getLocation(), leftPos, y, 0, textureY, background.getWidth(), stripHeight);
        return y + stripHeight;
    }

    /** The text field of Create's attribute filter, made narrower. */
    private void renderSearchField(GuiGraphics graphics, int x, int y, int fieldWidth) {
        ResourceLocation texture = AllGuiTextures.ATTRIBUTE_FILTER.getLocation();
        graphics.fill(x, y, x + 1, y + SLOT - 1, 0xFF373737);
        graphics.blit(texture, x + 1, y, 41, 125, fieldWidth - 2, SLOT);
        graphics.blit(texture, x + fieldWidth - 1, y, 175, 125, 1, SLOT);
    }

    private void renderScrollbar(GuiGraphics graphics) {
        if (maxScroll() > 0) {
            int x = leftPos + SCROLLBAR_X;
            int trackHeight = rows * SLOT;
            int handleY = gridTop() + (trackHeight - handleHeight()) * scrolledRows() / maxScroll();
            graphics.fill(x, gridTop(), x + SCROLLBAR_WIDTH, gridTop() + trackHeight, 0x60000000);
            graphics.fill(x, handleY, x + SCROLLBAR_WIDTH, handleY + handleHeight(), 0xFF373737);
            graphics.fill(x, handleY, x + SCROLLBAR_WIDTH - 1, handleY + handleHeight() - 1, 0xFFFFFFFF);
            graphics.fill(x + 1, handleY + 1, x + SCROLLBAR_WIDTH - 1, handleY + handleHeight() - 1, 0xFFC6C6C6);
        }
    }

    private int handleHeight() {
        return Math.max(10, rows * SLOT * rows / (rows + maxScroll()));
    }

    private void renderTiles(GuiGraphics graphics, int mouseX, int mouseY) {
        int hovered = indexAt(mouseX, mouseY);
        int first = scrolledRows() * COLUMNS;
        for (int index = first; index < Math.min(shownTiles.size(), first + rows * COLUMNS); index++) {
            Tile tile = shownTiles.get(index);
            int x = leftPos + GRID_X + (index - first) % COLUMNS * SLOT;
            int y = gridTop() + (index - first) / COLUMNS * SLOT;
            graphics.renderItem(tile.stack, x + 1, y + 1);
            graphics.renderOutline(x, y, SLOT, SLOT, menu.isEnabled(tile.entry) ? GREEN : RED);
            if (index == hovered) {
                renderSlotHighlight(graphics, x + 1, y + 1, 0);
            }
        }
    }

    @Override
    protected void renderForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.renderForeground(graphics, mouseX, mouseY, partialTicks);
        int index = indexAt(mouseX, mouseY);
        if (index >= 0 && !draggingScrollbar) {
            Tile tile = shownTiles.get(index);
            List<Component> tooltip = new ArrayList<>(getTooltipFromContainerItem(tile.stack));
            tooltip.add(menu.isEnabled(tile.entry)
                    ? Component.translatable("create_craft_tacz.gui.enabled").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("create_craft_tacz.gui.disabled").withStyle(ChatFormatting.RED));
            graphics.renderTooltip(font, tooltip, tile.stack.getTooltipImage(), tile.stack, mouseX, mouseY);
        }
    }

    @Override
    protected int getTitleColor() {
        return 0x303030;
    }

    // ------------------------------------------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int index = indexAt(mouseX, mouseY);
        if (index >= 0) {
            setFocused(null);
            toggle(shownTiles.get(index).entry);
            return true;
        }
        if (maxScroll() > 0 && mouseX >= leftPos + SCROLLBAR_X && mouseX < leftPos + SCROLLBAR_X + SCROLLBAR_WIDTH
                && mouseY >= gridTop() && mouseY < gridTop() + rows * SLOT) {
            draggingScrollbar = true;
            scrollToMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void toggle(TaczEntry entry) {
        boolean enable = !menu.isEnabled(entry);
        menu.setEnabled(entry, enable);
        PacketDistributor.sendToServer(new FilterPackets.SetEnabled(entry, enable));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, enable ? 1.2f : 0.9f));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollToMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= leftPos && mouseX < leftPos + background.getWidth()
                && mouseY >= topPos && mouseY < lowerPartTop() + background.getHeight()) {
            scroll = Mth.clamp(scroll - scrollY, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void scrollToMouse(double mouseY) {
        double position = (mouseY - gridTop() - handleHeight() / 2.0) / (rows * SLOT - handleHeight());
        scroll = Mth.clamp(position, 0, 1) * maxScroll();
    }

    // ------------------------------------------------------------------------------------------------- filter settings

    @Override
    protected List<IconButton> getTooltipButtons() {
        return List.of(denyList, allowList, respectData, ignoreData);
    }

    @Override
    protected List<MutableComponent> getTooltipDescriptions() {
        return List.of(CreateLang.translateDirect("gui.filter.deny_list.description"),
                CreateLang.translateDirect("gui.filter.allow_list.description"),
                CreateLang.translateDirect("gui.filter.respect_data.description"),
                CreateLang.translateDirect("gui.filter.ignore_data.description"));
    }

    /** A setting that is already active cannot be chosen again; Create draws its button green. */
    @Override
    protected boolean isButtonEnabled(IconButton button) {
        if (button == denyList) {
            return !menu.isDenyList();
        }
        if (button == allowList) {
            return menu.isDenyList();
        }
        if (button == respectData) {
            return !menu.respectsData();
        }
        return button != ignoreData || menu.respectsData();
    }
}
