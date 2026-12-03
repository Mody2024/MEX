package dev.almuddaththir.mex.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.client.ClientVaultlingState;
import dev.almuddaththir.mex.container.VaultlingContainer;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import dev.almuddaththir.mex.net.MexNetwork;
import dev.almuddaththir.mex.net.VaultlingCommandMessage;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Vaultling management panel.
 *
 * <p>Left: the vault grid with per-slot filter and protection state drawn on the slot.
 * Right: live storage statistics, the four movement/storage commands and the per-slot
 * filter/protect controls that act on the last hovered slot.</p>
 */
public class VaultlingScreen extends ContainerScreen<VaultlingContainer> {
    private static final int PANEL_WIDTH = 302;
    private static final int PANEL_HEIGHT = 236;
    private static final int PANEL_X = 184;
    /** Top of the panel's command buttons, under the four stat lines. */
    private static final int COMMANDS_Y = 76;
    private int hoveredVaultSlot = -1;

    public VaultlingScreen(VaultlingContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.vaultling"));
        this.xSize = PANEL_WIDTH;
        this.ySize = PANEL_HEIGHT;
        // The player inventory sits at y=112 in the container, so the title goes above it
        // rather than 2 px into its first row (which is what the old height maths did).
        this.playerInventoryTitleY = 100;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.guiLeft + PANEL_X;
        int commands = this.guiTop + COMMANDS_Y;
        this.addButton(new Button(x, commands, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.follow"),
            b -> send(VaultlingCommandMessage.FOLLOW)));
        this.addButton(new Button(x + 54, commands, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.home"),
            b -> send(VaultlingCommandMessage.HOME)));
        this.addButton(new Button(x, commands + 22, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.stay"),
            b -> send(VaultlingCommandMessage.STAY)));
        this.addButton(new Button(x + 54, commands + 22, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.collect"),
            b -> send(VaultlingCommandMessage.COLLECT_NOW)));
        this.addButton(new Button(x, commands + 44, 104, 18,
            new TranslationTextComponent("gui.mex.vaultling.deposit_now"),
            b -> send(VaultlingCommandMessage.DEPOSIT_NOW)));
        this.addButton(new Button(x, commands + 66, 104, 18,
            new TranslationTextComponent("gui.mex.vaultling.sort"),
            b -> send(VaultlingCommandMessage.SORT)));

        // Per-slot rules act on the slot the mouse is over.
        this.addButton(new Button(x, commands + 92, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.protect"),
            b -> sendSlot(VaultlingCommandMessage.PROTECT_SLOT)));
        this.addButton(new Button(x + 54, commands + 92, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.filter"),
            b -> sendSlot(VaultlingCommandMessage.FILTER_SLOT)));
        this.addButton(new Button(x, commands + 114, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.unprotect"),
            b -> sendSlot(VaultlingCommandMessage.UNPROTECT_SLOT)));
        this.addButton(new Button(x + 54, commands + 114, 50, 18,
            new TranslationTextComponent("gui.mex.vaultling.clear_filter"),
            b -> sendSlot(VaultlingCommandMessage.CLEAR_FILTER)));
    }

    private void send(int action) {
        MexNetwork.CHANNEL.sendToServer(
            new VaultlingCommandMessage(this.container.getVaultlingEntityId(), action));
    }

    private void sendSlot(int action) {
        if (hoveredVaultSlot < 0) {
            return;
        }
        MexNetwork.CHANNEL.sendToServer(new VaultlingCommandMessage(
            this.container.getVaultlingEntityId(), action, hoveredVaultSlot));
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrices, float partialTicks,
                                                   int mouseX, int mouseY) {
        int left = this.guiLeft;
        int top = this.guiTop;
        fill(matrices, left, top, left + this.xSize, top + this.ySize, 0xFF131D26);
        fill(matrices, left + 2, top + 2, left + 4, top + this.ySize - 2, 0xFF2E6F8E);
        fill(matrices, left + PANEL_X - 6, top + 16, left + this.xSize - 6, top + this.ySize - 10,
            0xFF1B2B38);
        fill(matrices, left + 3, top + this.playerInventoryTitleY - 4,
            left + PANEL_X - 8, top + this.playerInventoryTitleY - 2, 0xFF2E6F8E);

        hoveredVaultSlot = -1;
        for (Slot slot : this.container.inventorySlots) {
            int x = left + slot.xPos;
            int y = top + slot.yPos;
            boolean vaultSlot = slot.slotNumber < VaultlingContainer.PAGE_SIZE;
            // Slots beyond the current pod size exist but are sealed: drawn dark and inert,
            // so an un-upgraded vault does not look like it has 27 free slots.
            boolean sealed = vaultSlot && !slot.isEnabled();
            fill(matrices, x - 1, y - 1, x + 17, y + 17, 0xFF0B141B);
            fill(matrices, x, y, x + 16, y + 16,
                sealed ? 0xFF10181E : vaultSlot ? 0xFF22394A : 0xFF1A2733);
            if (vaultSlot && !sealed && mouseX >= x && mouseX < x + 16
                    && mouseY >= y && mouseY < y + 16) {
                // Track the hovered vault slot so the filter/protect buttons know the target.
                hoveredVaultSlot = slot.getSlotIndex();
            }
            if (vaultSlot && !sealed && slot.getHasStack()) {
                String itemId = dev.almuddaththir.mex.entity.VaultlingEntity
                    .idOf(slot.getStack());
                if (ClientVaultlingState.isProtected(itemId)) {
                    fill(matrices, x, y, x + 16, y + 2, 0xFFE0A030);
                    fill(matrices, x, y, x + 2, y + 16, 0xFFE0A030);
                }
            }
            if (vaultSlot && ClientVaultlingState.hasFilter(slot.getSlotIndex())
                    && !slot.getHasStack()) {
                // Filtered-but-empty slots get a marker so the rule stays visible.
                fill(matrices, x + 6, y + 6, x + 10, y + 10, 0xFF3AA0C8);
            }
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrices, int mouseX, int mouseY) {
        this.font.drawString(matrices, this.title.getString(), 8, 5, 0xFF9FD8F0);
        this.font.drawString(matrices, this.playerInventory.getDisplayName().getString(),
            8, this.playerInventoryTitleY, 0xFF7FA8BF);

        int id = this.container.getVaultlingEntityId();
        int x = PANEL_X;
        int y = 22;
        this.font.drawString(matrices, new TranslationTextComponent(
            "gui.mex.vaultling.storage").getString(), x, y, 0xFF9FD8F0);
        if (!ClientVaultlingState.matches(id)) {
            this.font.drawString(matrices, new TranslationTextComponent(
                "gui.mex.vaultling.syncing").getString(), x, y + 13, 0xFF7FA8BF);
            return;
        }
        int slots = this.container.getVaultInventory().getSizeInventory();
        int capacity = ClientVaultlingState.getCapacity();
        this.font.drawString(matrices, new TranslationTextComponent("gui.mex.vaultling.pod",
            ClientVaultlingState.getPodLevel()).getString(), x, y + 11, 0xFFCFE8F2);
        this.font.drawString(matrices, ClientVaultlingState.getStored() + " / "
            + (slots * capacity), x, y + 21, 0xFFCFE8F2);
        this.font.drawString(matrices, new TranslationTextComponent("gui.mex.vaultling.per_slot",
            capacity).getString(), x, y + 31, 0xFF7FA8BF);

        java.util.Set<String> protectedIds = ClientVaultlingState.getProtectedItems();
        if (!protectedIds.isEmpty()) {
            int listY = 214;
            this.font.drawString(matrices, new TranslationTextComponent(
                "gui.mex.vaultling.protected_list").getString(), x, listY, 0xFFE0A030);
            int line = 0;
            for (String protectedId : protectedIds) {
                if (line >= 2) {
                    break;
                }
                this.font.drawString(matrices, "\u00b7 " + shortId(protectedId), x + 4,
                    listY + 10 + line * 10, 0xFFCFE8F2);
                line++;
            }
        }
    }

    private static String shortId(String id) {
        int colon = id.indexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        return path.replace('_', ' ');
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        super.render(matrices, mouseX, mouseY, partialTicks);

        if (hoveredVaultSlot >= 0 && hoveredVaultSlot < this.container
                .getVaultInventory().getSizeInventory()) {
            String filter = ClientVaultlingState.getFilter(hoveredVaultSlot);
            if (!filter.isEmpty()) {
                this.renderTooltip(matrices, new TranslationTextComponent(
                    "gui.mex.vaultling.filter_active", shortId(filter))
                        .mergeStyle(TextFormatting.AQUA), mouseX, mouseY);
            }
            // Vault slot numbers are their inventory indices, so this is a direct lookup.
            Slot hovered = hoveredVaultSlot < this.container.inventorySlots.size()
                ? this.container.inventorySlots.get(hoveredVaultSlot) : null;
            if (hovered != null && ClientVaultlingState.isProtected(
                    VaultlingEntity.idOf(hovered.getStack()))) {
                this.renderTooltip(matrices, new TranslationTextComponent(
                    "gui.mex.vaultling.protected_active").mergeStyle(TextFormatting.GOLD),
                    mouseX, mouseY);
            }
        }
        this.renderHoveredTooltip(matrices, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
