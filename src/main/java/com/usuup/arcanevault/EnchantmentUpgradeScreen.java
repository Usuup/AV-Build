package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class EnchantmentUpgradeScreen extends AbstractContainerScreen<EnchantmentUpgradeMenu> {
    private record Option(ResourceKey<Enchantment> key, int level) { }

    private final List<Option> options = new ArrayList<>();
    private int selectedIndex;
    private EnchantmentUpgradeService.XpSource xpSource = EnchantmentUpgradeService.XpSource.PLAYER;
    private Button previousButton;
    private Button nextButton;
    private Button xpSourceButton;
    private Button upgradeButton;

    public EnchantmentUpgradeScreen(EnchantmentUpgradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, Component.empty(), 320, 250);
        titleLabelX = 8;
        titleLabelY = 7;
        inventoryLabelX = 8;
        inventoryLabelY = 148;
    }

    @Override
    protected void init() {
        super.init();
        previousButton = addRenderableWidget(Button.builder(Component.translatable(
                "gui.arcanevault.enchantment_upgrade.previous"), button -> moveSelection(-1))
                .bounds(leftPos + 210, topPos + 42, 20, 20).build());
        nextButton = addRenderableWidget(Button.builder(Component.translatable(
                "gui.arcanevault.enchantment_upgrade.next"), button -> moveSelection(1))
                .bounds(leftPos + 290, topPos + 42, 20, 20).build());
        xpSourceButton = addRenderableWidget(Button.builder(xpSourceLabel(), button -> {
            xpSource = xpSource == EnchantmentUpgradeService.XpSource.PLAYER
                    ? EnchantmentUpgradeService.XpSource.LEYLINE : EnchantmentUpgradeService.XpSource.PLAYER;
            updateButtons();
        }).bounds(leftPos + 210, topPos + 75, 100, 20).build());
        upgradeButton = addRenderableWidget(Button.builder(Component.translatable(
                "gui.arcanevault.enchantment_upgrade.upgrade"), button -> requestUpgrade())
                .bounds(leftPos + 210, topPos + 103, 100, 20).build());
        refreshOptions();
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshOptions();
        updateButtons();
    }

    private void refreshOptions() {
        List<Option> found = new ArrayList<>();
        ItemStack target = menu.inputs().getItem(0);
        if (!target.isEmpty()) {
            ItemEnchantments enchantments = target.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                ResourceKey<Enchantment> key = holder.unwrapKey().orElse(null);
                if (key == null || EnchantmentUpgradeCatalog.get(key) == null) continue;
                found.add(new Option(key, enchantments.getLevel(holder)));
            }
        }
        found.sort(Comparator.comparing(option -> option.key().identifier().toString()));
        if (!found.equals(options)) {
            options.clear();
            options.addAll(found);
            selectedIndex = Math.max(0, Math.min(selectedIndex, options.size() - 1));
        }
    }

    private void moveSelection(int direction) {
        if (options.isEmpty()) return;
        selectedIndex = Math.floorMod(selectedIndex + direction, options.size());
        updateButtons();
    }

    private Option selectedOption() {
        return options.isEmpty() ? null : options.get(Math.max(0, Math.min(selectedIndex, options.size() - 1)));
    }

    private EnchantmentUpgradeService.UpgradeRecipe selectedRecipe() {
        Option option = selectedOption();
        if (option == null) return null;
        return EnchantmentUpgradeService.getRecipe(option.key(), option.level(), menu.inputs().getItem(0)).orElse(null);
    }

    private Component xpSourceLabel() {
        return Component.translatable(xpSource == EnchantmentUpgradeService.XpSource.PLAYER
                ? "gui.arcanevault.enchantment_upgrade.xp_player"
                : "gui.arcanevault.enchantment_upgrade.xp_leyline");
    }

    private void updateButtons() {
        if (previousButton == null) return;
        previousButton.active = options.size() > 1;
        nextButton.active = options.size() > 1;
        xpSourceButton.setMessage(xpSourceLabel());
        EnchantmentUpgradeService.UpgradeRecipe recipe = selectedRecipe();
        upgradeButton.active = recipe != null && hasRequiredInputs(recipe)
                && ClientPlayNetworking.canSend(EnchantmentUpgradeRequestPayload.TYPE);
    }

    private boolean hasRequiredInputs(EnchantmentUpgradeService.UpgradeRecipe recipe) {
        ItemStack target = menu.inputs().getItem(0);
        ItemStack tile = menu.inputs().getItem(1);
        ItemStack equipment = menu.inputs().getItem(2);
        ItemStack material = menu.inputs().getItem(3);
        return !target.isEmpty() && target.getCount() == 1
                && !tile.isEmpty() && tile.getCount() >= recipe.upgradeItemCount()
                && recipe.upgradeItem().test(tile)
                && !equipment.isEmpty() && equipment.getCount() >= recipe.equipmentMaterialCount()
                && EnchantmentUpgradeService.resolveEquipmentMaterial(target)
                    .map(ingredient -> ingredient.test(equipment)).orElse(false)
                && !material.isEmpty() && material.getCount() >= recipe.enchantmentMaterialCount()
                && recipe.enchantmentMaterial().test(material);
    }

    private void requestUpgrade() {
        Option option = selectedOption();
        if (option == null || !ClientPlayNetworking.canSend(EnchantmentUpgradeRequestPayload.TYPE)) return;
        ClientPlayNetworking.send(new EnchantmentUpgradeRequestPayload(menu.containerId,
                option.key().identifier().getNamespace(),
                option.key().identifier().getPath(), xpSource.ordinal()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF10151D);
        graphics.fill(leftPos + 6, topPos + 24, leftPos + 194, topPos + 143, 0xFF202733);
        graphics.fill(leftPos + 202, topPos + 24, leftPos + 314, topPos + 143, 0xFF18212C);
        graphics.fill(leftPos + 6, topPos + 151, leftPos + 194, topPos + 245, 0xFF202733);
        graphics.fill(leftPos + 202, topPos + 151, leftPos + 314, topPos + 245, 0xFF18212C);
        graphics.fill(leftPos + 6, topPos + 23, leftPos + 314, topPos + 24, 0xFF64748B);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.target"),
                leftPos + 18, topPos + 36, 0xFFE8EAF0, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.tile"),
                leftPos + 62, topPos + 36, 0xFFE8EAF0, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.equipment_material"),
                leftPos + 106, topPos + 36, 0xFFE8EAF0, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.enchantment_material"),
                leftPos + 150, topPos + 36, 0xFFE8EAF0, false);

        Option option = selectedOption();
        if (option == null) {
            graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.none"),
                    leftPos + 210, topPos + 30, 0xFFB8C2D1, false);
            return;
        }

        String namespace = option.key().identifier().getNamespace();
        String path = option.key().identifier().getPath();
        Component enchantmentName = Component.translatable("enchantment." + namespace + "." + path);
        graphics.text(font, enchantmentName, leftPos + 234, topPos + 45, 0xFFE8EAF0, false);

        EnchantmentUpgradeCatalog.Definition definition = EnchantmentUpgradeCatalog.get(option.key());
        if (definition == null) return;
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.rarity",
                Component.translatable(definition.rarity().translationKey())),
                leftPos + 210, topPos + 64, TextColor.fromLegacyFormat(definition.rarity().color()).getValue(), false);

        EnchantmentUpgradeService.UpgradeRecipe recipe = selectedRecipe();
        if (definition.locked() || !definition.rarity().isUpgradeable()) {
            graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.locked"),
                    leftPos + 210, topPos + 132, 0xFFFFA0A0, false);
            return;
        }
        if (recipe == null) {
            graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.max_level"),
                    leftPos + 210, topPos + 132, 0xFFFFA0A0, false);
            return;
        }

        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.level",
                option.level(), recipe.toLevel()), leftPos + 210, topPos + 132, 0xFFE8EAF0, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.tile_cost",
                recipe.upgradeItemCount(), "Upgrade Tile"), leftPos + 210, topPos + 144, 0xFFB8C2D1, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.equipment_cost",
                recipe.equipmentMaterialCount(), equipmentMaterialName(menu.inputs().getItem(0))),
                leftPos + 210, topPos + 156, 0xFFB8C2D1, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.enchantment_cost",
                recipe.enchantmentMaterialCount(), ingredientName(recipe.enchantmentMaterial())),
                leftPos + 210, topPos + 168, 0xFFB8C2D1, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.player_cost",
                recipe.playerExperienceLevelCost()), leftPos + 210, topPos + 180, 0xFFB8C2D1, false);
        graphics.text(font, Component.translatable("gui.arcanevault.enchantment_upgrade.leyline_cost",
                recipe.leylineExperienceCost()), leftPos + 210, topPos + 192, 0xFFB8C2D1, false);
    }

    private static String equipmentMaterialName(ItemStack target) {
        if (target.isEmpty()) return "?";
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(target.getItem()).getPath();
        if (path.startsWith("wooden_")) return "Planks";
        return EnchantmentUpgradeService.resolveEquipmentMaterial(target)
                .map(EnchantmentUpgradeScreen::ingredientName).orElse("Unsupported");
    }

    private static String ingredientName(Ingredient ingredient) {
        var holder = ingredient.getSingleItem().orElse(null);
        if (holder == null) return "Unknown";
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(holder.value()).getPath();
        if (path.endsWith("_planks")) return "Planks";
        return new ItemStack(holder.value()).getHoverName().getString();
    }
}
