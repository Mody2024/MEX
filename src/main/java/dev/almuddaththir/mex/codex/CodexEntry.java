package dev.almuddaththir.mex.codex;

import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * A single Codex entry: a discoverable piece of knowledge.
 *
 * <p>Entries are data objects, not hardcoded UI: the Codex screen renders whatever
 * the registry contains, so new content automatically appears.</p>
 */
public final class CodexEntry {
    private final String id;
    private final CodexCategory category;
    private final String titleKey;
    private final String bodyKey;
    private final ItemStack icon;
    private final String unlockHintKey;
    private final int requiredProgress;

    public CodexEntry(String id, CodexCategory category, String titleKey, String bodyKey,
                      ItemStack icon, String unlockHintKey, int requiredProgress) {
        this.id = id;
        this.category = category;
        this.titleKey = titleKey;
        this.bodyKey = bodyKey;
        this.icon = icon;
        this.unlockHintKey = unlockHintKey;
        this.requiredProgress = requiredProgress;
    }

    public String getId() { return id; }
    public CodexCategory getCategory() { return category; }
    public TranslationTextComponent getTitle() { return new TranslationTextComponent(titleKey); }
    public TranslationTextComponent getBody() { return new TranslationTextComponent(bodyKey); }
    public TranslationTextComponent getHint() { return new TranslationTextComponent(unlockHintKey); }
    public ItemStack getIcon() { return icon; }
    public int getRequiredProgress() { return requiredProgress; }
}
