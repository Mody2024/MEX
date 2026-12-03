package dev.almuddaththir.mex.client.codex;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.client.render.WeaponPreviewRenderer;
import dev.almuddaththir.mex.codex.CodexCategory;
import dev.almuddaththir.mex.codex.CodexEntry;
import dev.almuddaththir.mex.codex.CodexRegistry;
import java.util.List;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * The MEX Codex: a discovery browser with category tabs, a paged entry list, entry text,
 * a completion summary, and a rotating 3D preview of the focused artwork.
 *
 * <p>Progress comes from {@link CodexClientState}, the mirror the server pushes on login
 * and after every unlock. Reading the player's persistent NBT here always produced an
 * empty result because that data is server-side only.</p>
 */
public class CodexScreen extends Screen {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 190;
    /** Entry rows that fit between the header and the panel bottom. */
    private static final int ROWS = 7;
    private static final int ROW_HEIGHT = 18;
    private static final int LIST_WIDTH = 120;
    private CodexCategory category = CodexCategory.WEAPONS;
    private int selected = 0;
    private int page = 0;
    private float rotation = 0.0F;
    private long lastFrame = 0L;

    public CodexScreen() {
        super(new TranslationTextComponent("gui.mex.codex.title"));
    }

    @Override
    protected void init() {
        this.buttons.clear();
        this.children.clear();
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        int tabWidth = PANEL_WIDTH / CodexCategory.values().length;
        CodexCategory[] categories = CodexCategory.values();
        for (int i = 0; i < categories.length; i++) {
            CodexCategory cat = categories[i];
            this.addButton(new Button(left + i * tabWidth, top - 20, tabWidth - 2, 18,
                new TranslationTextComponent(cat.getTranslationKey()).mergeStyle(TextFormatting.WHITE),
                b -> {
                    if (this.category != cat) {
                        this.category = cat;
                        this.selected = 0;
                        this.page = 0;
                    }
                }));
        }
        int footer = top + PANEL_HEIGHT + 4;
        this.addButton(new Button(left + 6, footer, 52, 18,
            new TranslationTextComponent("gui.mex.codex.prev"), b -> turnPage(-1)));
        this.addButton(new Button(left + 62, footer, 52, 18,
            new TranslationTextComponent("gui.mex.codex.next"), b -> turnPage(1)));
        this.addButton(new Button(left + PANEL_WIDTH - 62, footer, 60, 18,
            new TranslationTextComponent("gui.done"), b -> this.closeScreen()));
    }

    private void turnPage(int direction) {
        List<CodexEntry> entries = CodexRegistry.byCategory(category);
        int pages = pageCount(entries.size());
        this.page = MathHelper.clamp(this.page + direction, 0, Math.max(0, pages - 1));
        this.selected = MathHelper.clamp(this.page * ROWS, 0, Math.max(0, entries.size() - 1));
    }

    private static int pageCount(int entryCount) {
        return Math.max(1, (entryCount + ROWS - 1) / ROWS);
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        long now = System.currentTimeMillis();
        if (lastFrame != 0L) {
            rotation += MathHelper.clamp((now - lastFrame) / 1000.0F, 0.0F, 0.1F) * 42.0F;
        }
        lastFrame = now;
        if (rotation > 360.0F) {
            rotation -= 360.0F;
        }

        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        fill(matrices, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xE0101318);
        fill(matrices, left, top, left + PANEL_WIDTH, top + 16, 0xFF243040);

        List<CodexEntry> entries = CodexRegistry.byCategory(category);

        this.font.drawString(matrices, this.title.getString(), left + 6, top + 4, 0xFFFFFF);
        String progressText = CodexClientState.unlockedCount() + "/" + CodexRegistry.size()
            + " (" + CodexClientState.percent() + "%)";
        this.font.drawString(matrices, progressText,
            left + PANEL_WIDTH - 8 - this.font.getStringWidth(progressText), top + 4, 0x7FE0C0);

        if (entries.isEmpty()) {
            this.font.drawString(matrices, "No entries", left + 10, top + 30, 0x888888);
            super.render(matrices, mouseX, mouseY, partialTicks);
            return;
        }

        int pages = pageCount(entries.size());
        this.page = MathHelper.clamp(this.page, 0, pages - 1);
        int first = this.page * ROWS;
        this.selected = MathHelper.clamp(this.selected, 0, entries.size() - 1);
        // Keep the focused entry inside the visible page so keyboard/entry clicks never
        // address an entry the player cannot see.
        if (this.selected < first || this.selected >= first + ROWS) {
            this.page = this.selected / ROWS;
            first = this.page * ROWS;
        }

        int listLeft = left + 6;
        int listTop = top + 22;
        int last = Math.min(entries.size(), first + ROWS);
        for (int i = first; i < last; i++) {
            CodexEntry entry = entries.get(i);
            boolean unlocked = CodexClientState.isUnlocked(entry.getId());
            int row = i - first;
            int y = listTop + row * ROW_HEIGHT;
            if (i == selected) {
                fill(matrices, listLeft - 2, y - 2, listLeft + LIST_WIDTH, y + 14, 0xFF3E5A78);
            }
            String name = unlocked ? entry.getTitle().getString()
                : TextFormatting.OBFUSCATED + "????????";
            this.font.drawString(matrices, this.font.trimStringToWidth(name, LIST_WIDTH - 6),
                listLeft + 2, y, unlocked ? 0xFFE0E0 : 0xFF606060);
        }

        if (pages > 1) {
            String pageText = (this.page + 1) + "/" + pages;
            this.font.drawString(matrices, pageText, left + 122, top + PANEL_HEIGHT - 12, 0x9AA8B8);
        }

        CodexEntry current = entries.get(selected);
        boolean unlocked = CodexClientState.isUnlocked(current.getId());
        int previewX = left + 210;
        int previewY = top + 78;
        if (unlocked) {
            WeaponPreviewRenderer.drawRotatingItem(this, current.getIcon(),
                previewX, previewY, 46.0F, rotation, 22.0F, partialTicks);
            int textX = left + 132;
            int textY = top + 30;
            this.font.drawString(matrices, current.getTitle().getString(), textX, textY, 0xFFD080);
            this.font.func_238422_b_(matrices, current.getBody().func_241878_f(), textX, textY + 14, 0xDDDDDD);
        } else {
            this.font.drawString(matrices, "Locked", previewX - 24, previewY, 0x888888);
            this.font.func_238422_b_(matrices, current.getHint().func_241878_f(), left + 132, top + 34, 0xAAAAAA);
        }

        super.render(matrices, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        List<CodexEntry> entries = CodexRegistry.byCategory(category);
        int first = this.page * ROWS;
        int last = Math.min(entries.size(), first + ROWS);
        for (int i = first; i < last; i++) {
            int y = top + 22 + (i - first) * ROW_HEIGHT;
            if (mouseX >= left + 4 && mouseX <= left + 4 + LIST_WIDTH && mouseY >= y - 2 && mouseY <= y + 14) {
                this.selected = i;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        turnPage(delta < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
