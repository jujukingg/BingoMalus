package com.bingomalus.client.gui;

import com.bingomalus.client.BingoKeyBindings;
import com.bingomalus.client.ClientBingoState;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.ChallengeType;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.model.PlayerStatusSnapshot;
import com.bingomalus.model.RoundHistoryEntry;
import com.bingomalus.network.AddChallengePacket;
import com.bingomalus.network.AddMalusPacket;
import com.bingomalus.network.AdminActionPacket;
import com.bingomalus.network.BingoNetwork;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Menu GUI BingoMalus ouvert avec la touche [B], habillé avec nos textures pixel-art (widgets.png) :
 *  - Onglet 0 (Partie) : Grille/historique 5x2 ciselée, statut des joueurs, catalogue des malus + tooltips
 *  - Onglet 1 (Défis)  : Liste des défis de la roue + éditeur OP pour ajouter / activer / supprimer des défis
 *  - Onglet 2 (Malus)  : Liste des malus de la roue + éditeur OP pour ajouter / activer / supprimer des malus
 */
@OnlyIn(Dist.CLIENT)
public class BingoMenuScreen extends Screen {
    private static final int GUI_W = 368;
    private static final int GUI_H = 228;

    private static final int TAB_OVERVIEW = 0;
    private static final int TAB_DEFIS = 1;
    private static final int TAB_MALUS = 2;

    private int activeTab = TAB_OVERVIEW;
    private int defiScrollOffset = 0;
    private int malusScrollOffset = 0;
    private int overviewMalusScroll = 0;

    private int newDefiTypeIdx = 0;
    private TextFieldWidget defiNameField;
    private TextFieldWidget defiTargetField;
    private TextFieldWidget defiCountField;

    private int newMalusCatIdx = 0;
    private TextFieldWidget malusNameField;
    private TextFieldWidget malusParamField;
    private TextFieldWidget malusDurationField;

    private int left;
    private int top;

    public BingoMenuScreen() {
        super(new StringTextComponent("BingoMalus"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void onStateUpdated() {
        if (this.minecraft != null) {
            rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        super.init();
        this.left = (this.width - GUI_W) / 2;
        this.top = (this.height - GUI_H) / 2;
        rebuildWidgets();
    }

    private void rebuildWidgets() {
        String savedDefiName = defiNameField != null ? defiNameField.getValue() : "";
        String savedDefiTarget = defiTargetField != null ? defiTargetField.getValue() : "minecraft:diamond";
        String savedDefiCount = defiCountField != null ? defiCountField.getValue() : "1";

        String savedMalusName = malusNameField != null ? malusNameField.getValue() : "";
        String savedMalusParam = malusParamField != null ? malusParamField.getValue() : "NO_IRON_PICKAXE";
        String savedMalusDur = malusDurationField != null ? malusDurationField.getValue() : "0";

        this.buttons.clear();
        this.children.clear();
        this.defiNameField = null;
        this.defiTargetField = null;
        this.defiCountField = null;
        this.malusNameField = null;
        this.malusParamField = null;
        this.malusDurationField = null;

        ClientBingoState state = ClientBingoState.get();

        String tabOverview = BingoLang.t("bingomalus.menu.tab_overview");
        String tabDefis = BingoLang.t("bingomalus.menu.tab_challenges");
        String tabMalus = BingoLang.t("bingomalus.menu.tab_malus");
        addButton(new Button(left + 94, top + 5, 42, 16,
                new StringTextComponent(activeTab == TAB_OVERVIEW ? "§e" + tabOverview : tabOverview),
                b -> { activeTab = TAB_OVERVIEW; rebuildWidgets(); }));

        addButton(new Button(left + 138, top + 5, 38, 16,
                new StringTextComponent(activeTab == TAB_DEFIS ? "§e" + tabDefis : tabDefis),
                b -> { activeTab = TAB_DEFIS; rebuildWidgets(); }));

        addButton(new Button(left + 178, top + 5, 38, 16,
                new StringTextComponent(activeTab == TAB_MALUS ? "§e" + tabMalus : tabMalus),
                b -> { activeTab = TAB_MALUS; rebuildWidgets(); }));

        if (state.localPlayerIsOp) {
            boolean unlimited = state.totalRoundTicks <= 0;
            String timerBtnTxt = unlimited
                    ? "§b" + BingoLang.t("bingomalus.menu.timer_unlimited")
                    : ("§7" + (state.totalRoundTicks / 20) + "s");
            addButton(new Button(left + 219, top + 5, 52, 16,
                    new StringTextComponent(timerBtnTxt),
                    b -> BingoNetwork.CHANNEL.sendToServer(
                            new AdminActionPacket(AdminActionPacket.Action.TOGGLE_UNLIMITED_TIME, ""))));

            addButton(new Button(left + GUI_W - 94, top + 5, 70, 16,
                    new StringTextComponent("§6" + BingoLang.t("bingomalus.menu.spin_wheel")),
                    b -> {
                        BingoNetwork.CHANNEL.sendToServer(new AdminActionPacket(AdminActionPacket.Action.SPIN_WHEEL, ""));
                        if (this.minecraft != null) {
                            this.minecraft.setScreen(null);
                        }
                    }));
        }

        addButton(new Button(left + GUI_W - 21, top + 5, 16, 16,
                new StringTextComponent("X"),
                b -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(null);
                    }
                }));

        if (activeTab == TAB_DEFIS) {
            initDefisTabWidgets(state, savedDefiName, savedDefiTarget, savedDefiCount);
        } else if (activeTab == TAB_MALUS) {
            initMalusTabWidgets(state, savedMalusName, savedMalusParam, savedMalusDur);
        }
    }

    private void initDefisTabWidgets(ClientBingoState state, String savedName, String savedTarget, String savedCount) {
        int listX = left + 8;
        int listY = top + 28;
        int listW = state.localPlayerIsOp ? 204 : (GUI_W - 16);

        if (state.localPlayerIsOp) {
            addButton(new Button(listX + 5, listY + 155, 124, 16,
                    new StringTextComponent(BingoLang.t("bingomalus.menu.survival_pool", state.includeSurvivalPool ? "§aON" : "§cOFF")),
                    b -> BingoNetwork.CHANNEL.sendToServer(
                            new AdminActionPacket(AdminActionPacket.Action.TOGGLE_SURVIVAL_POOL, ""))));
        }
        addButton(new Button(listX + listW - 40, listY + 155, 16, 16, new StringTextComponent("^"),
                b -> { defiScrollOffset = Math.max(0, defiScrollOffset - 1); rebuildWidgets(); }));
        addButton(new Button(listX + listW - 21, listY + 155, 16, 16, new StringTextComponent("v"),
                b -> {
                    int maxOff = Math.max(0, state.challengePool.size() - 5);
                    defiScrollOffset = Math.min(maxOff, defiScrollOffset + 1);
                    rebuildWidgets();
                }));

        int visible = Math.min(5, Math.max(0, state.challengePool.size() - defiScrollOffset));
        for (int i = 0; i < visible; i++) {
            final ChallengeDefinition def = state.challengePool.get(defiScrollOffset + i);
            int rowY = listY + 18 + i * 27;
            if (state.localPlayerIsOp) {
                addButton(new Button(listX + listW - 46, rowY + 4, 24, 16,
                        new StringTextComponent(def.enabled ? "§aON" : "§cOFF"),
                        b -> BingoNetwork.CHANNEL.sendToServer(
                                new AdminActionPacket(AdminActionPacket.Action.TOGGLE_CHALLENGE, def.id))));
                addButton(new Button(listX + listW - 20, rowY + 4, 14, 16,
                        new StringTextComponent("§cX"),
                        b -> BingoNetwork.CHANNEL.sendToServer(
                                new AdminActionPacket(AdminActionPacket.Action.DELETE_CHALLENGE, def.id))));
            }
        }

        if (state.localPlayerIsOp) {
            int fx = left + 218;
            int fy = top + 28;
            int fw = 142;

            ChallengeType[] types = ChallengeType.values();
            ChallengeType sel = types[newDefiTypeIdx % types.length];
            addButton(new Button(fx + 6, fy + 20, fw - 12, 16,
                    new StringTextComponent(BingoLang.t("bingomalus.menu.type_btn", "§b" + sel.getShortLabel())),
                    b -> {
                        newDefiTypeIdx = (newDefiTypeIdx + 1) % ChallengeType.values().length;
                        rebuildWidgets();
                    }));

            defiNameField = new TextFieldWidget(this.font, fx + 6, fy + 50, fw - 12, 15, new StringTextComponent("Nom"));
            defiNameField.setMaxLength(48);
            defiNameField.setValue(savedName);
            addWidget(defiNameField);

            defiTargetField = new TextFieldWidget(this.font, fx + 6, fy + 80, fw - 44, 15, new StringTextComponent("ID"));
            defiTargetField.setMaxLength(96);
            defiTargetField.setValue(savedTarget);
            addWidget(defiTargetField);

            defiCountField = new TextFieldWidget(this.font, fx + fw - 34, fy + 80, 28, 15, new StringTextComponent("Qte"));
            defiCountField.setMaxLength(2);
            defiCountField.setValue(savedCount);
            addWidget(defiCountField);

            addButton(new Button(fx + 6, fy + 149, fw - 12, 20,
                    new StringTextComponent("§a" + BingoLang.t("bingomalus.menu.add_challenge")),
                    b -> submitNewChallenge()));
        }
    }

    private void initMalusTabWidgets(ClientBingoState state, String savedName, String savedParam, String savedDur) {
        int listX = left + 8;
        int listY = top + 28;
        int listW = state.localPlayerIsOp ? 204 : (GUI_W - 16);

        addButton(new Button(listX + listW - 40, listY + 155, 16, 16, new StringTextComponent("^"),
                b -> { malusScrollOffset = Math.max(0, malusScrollOffset - 1); rebuildWidgets(); }));
        addButton(new Button(listX + listW - 21, listY + 155, 16, 16, new StringTextComponent("v"),
                b -> {
                    int maxOff = Math.max(0, state.malusPool.size() - 5);
                    malusScrollOffset = Math.min(maxOff, malusScrollOffset + 1);
                    rebuildWidgets();
                }));

        int visible = Math.min(5, Math.max(0, state.malusPool.size() - malusScrollOffset));
        for (int i = 0; i < visible; i++) {
            final MalusDefinition def = state.malusPool.get(malusScrollOffset + i);
            int rowY = listY + 18 + i * 27;
            if (state.localPlayerIsOp) {
                addButton(new Button(listX + listW - 46, rowY + 4, 24, 16,
                        new StringTextComponent(def.enabled ? "§aON" : "§cOFF"),
                        b -> BingoNetwork.CHANNEL.sendToServer(
                                new AdminActionPacket(AdminActionPacket.Action.TOGGLE_MALUS, def.id))));
                addButton(new Button(listX + listW - 20, rowY + 4, 14, 16,
                        new StringTextComponent("§cX"),
                        b -> BingoNetwork.CHANNEL.sendToServer(
                                new AdminActionPacket(AdminActionPacket.Action.DELETE_MALUS, def.id))));
            }
        }

        if (state.localPlayerIsOp) {
            int fx = left + 218;
            int fy = top + 28;
            int fw = 142;

            MalusCategory[] cats = MalusCategory.values();
            MalusCategory sel = cats[newMalusCatIdx % cats.length];
            addButton(new Button(fx + 6, fy + 20, fw - 12, 16,
                    new StringTextComponent(BingoLang.t("bingomalus.menu.cat_btn", "§c" + sel.getShortLabel())),
                    b -> {
                        newMalusCatIdx = (newMalusCatIdx + 1) % MalusCategory.values().length;
                        MalusCategory nextCat = MalusCategory.values()[newMalusCatIdx];
                        if (malusParamField != null) {
                            malusParamField.setValue(defaultParamForCategory(nextCat));
                        }
                        if (malusDurationField != null) {
                            malusDurationField.setValue(nextCat == MalusCategory.TRAP ? "12" : "0");
                        }
                        rebuildWidgets();
                    }));

            malusNameField = new TextFieldWidget(this.font, fx + 6, fy + 50, fw - 12, 15, new StringTextComponent("Nom"));
            malusNameField.setMaxLength(48);
            malusNameField.setValue(savedName);
            addWidget(malusNameField);

            malusParamField = new TextFieldWidget(this.font, fx + 6, fy + 80, fw - 44, 15, new StringTextComponent("Param"));
            malusParamField.setMaxLength(180);
            malusParamField.setValue(savedParam);
            addWidget(malusParamField);

            malusDurationField = new TextFieldWidget(this.font, fx + fw - 34, fy + 80, 28, 15, new StringTextComponent("Sec"));
            malusDurationField.setMaxLength(3);
            malusDurationField.setValue(savedDur);
            addWidget(malusDurationField);

            addButton(new Button(fx + 6, fy + 149, fw - 12, 20,
                    new StringTextComponent("§c" + BingoLang.t("bingomalus.menu.add_malus")),
                    b -> submitNewMalus()));
        }
    }

    private void submitNewChallenge() {
        if (defiNameField == null || defiTargetField == null || defiCountField == null) {
            return;
        }
        String title = defiNameField.getValue().trim();
        String target = defiTargetField.getValue().trim();
        if (target.isEmpty()) target = "minecraft:diamond";
        if (title.isEmpty()) title = target;
        int count = 1;
        try {
            count = Math.max(1, Math.min(64, Integer.parseInt(defiCountField.getValue().trim())));
        } catch (NumberFormatException ignored) {
        }
        ChallengeType type = ChallengeType.values()[newDefiTypeIdx % ChallengeType.values().length];
        String icon = (type == ChallengeType.KILL) ? "minecraft:iron_sword" : target;

        ChallengeDefinition def = new ChallengeDefinition(
                "gui_" + (System.currentTimeMillis() % 100000),
                title, type, target, count, icon, true, true, 12);
        BingoNetwork.CHANNEL.sendToServer(new AddChallengePacket(def));
        defiNameField.setValue("");
    }

    private static String defaultParamForCategory(MalusCategory cat) {
        switch (cat) {
            case RULE:
                return "NO_IRON_PICKAXE";
            case POTION:
                return "minecraft:nausea:0";
            case SABOTAGE:
                return "INVERT_CONTROLS";
            case INVENTORY_LOSS:
                return "1";
            case AMBUSH:
                return "RANDOM_AMBUSH";
            case TRAP:
                return "RANDOM_TRAP";
            case COMMAND:
            default:
                return "effect give {player} minecraft:levitation 10 1";
        }
    }

    private void submitNewMalus() {
        if (malusNameField == null || malusParamField == null || malusDurationField == null) {
            return;
        }
        String name = malusNameField.getValue().trim();
        String param = malusParamField.getValue().trim();
        int dur = 0;
        try {
            dur = Math.max(0, Math.min(600, Integer.parseInt(malusDurationField.getValue().trim())));
        } catch (NumberFormatException ignored) {
        }
        MalusCategory cat = MalusCategory.values()[newMalusCatIdx % MalusCategory.values().length];
        if (name.isEmpty()) name = cat.getDisplayName();
        MalusDefinition def = new MalusDefinition(
                "gui_m_" + (System.currentTimeMillis() % 100000),
                name, "Custom [" + cat.getShortLabel() + "] : " + param,
                cat, param, dur, cat.getDefaultIcon(), true, true, 12);
        BingoNetwork.CHANNEL.sendToServer(new AddMalusPacket(def));
        malusNameField.setValue("");
    }

    @Override
    public void tick() {
        super.tick();
        if (defiNameField != null) defiNameField.tick();
        if (defiTargetField != null) defiTargetField.tick();
        if (defiCountField != null) defiCountField.tick();
        if (malusNameField != null) malusNameField.tick();
        if (malusParamField != null) malusParamField.tick();
        if (malusDurationField != null) malusDurationField.tick();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = (defiNameField != null && defiNameField.isFocused())
                || (defiTargetField != null && defiTargetField.isFocused())
                || (defiCountField != null && defiCountField.isFocused())
                || (malusNameField != null && malusNameField.isFocused())
                || (malusParamField != null && malusParamField.isFocused())
                || (malusDurationField != null && malusDurationField.isFocused());

        if (!typing && BingoKeyBindings.OPEN_MENU != null && BingoKeyBindings.OPEN_MENU.matches(keyCode, scanCode)) {
            if (this.minecraft != null) {
                this.minecraft.setScreen(null);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        ClientBingoState state = ClientBingoState.get();
        int step = delta > 0 ? -1 : 1;
        if (activeTab == TAB_DEFIS) {
            int maxOff = Math.max(0, state.challengePool.size() - 5);
            defiScrollOffset = Math.max(0, Math.min(maxOff, defiScrollOffset + step));
            rebuildWidgets();
            return true;
        } else if (activeTab == TAB_MALUS) {
            int maxOff = Math.max(0, state.malusPool.size() - 5);
            malusScrollOffset = Math.max(0, Math.min(maxOff, malusScrollOffset + step));
            rebuildWidgets();
            return true;
        } else if (activeTab == TAB_OVERVIEW) {
            int enabledCount = 0;
            for (MalusDefinition m : state.malusPool) {
                if (m.enabled) enabledCount++;
            }
            int maxOff = Math.max(0, enabledCount - 5);
            overviewMalusScroll = Math.max(0, Math.min(maxOff, overviewMalusScroll + step));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(ms);

        ClientBingoState state = ClientBingoState.get();

        // Cadre principal 9-slice obsidienne & or texturé
        HudColors.drawTexturedPanel(ms, left, top, GUI_W, GUI_H, HudColors.PANEL_OBSIDIAN_U);
        AbstractGui.fill(ms, left + 3, top + 3, left + GUI_W - 3, top + 24, 0xCC0C0D12);
        AbstractGui.fill(ms, left + 3, top + 24, left + GUI_W - 3, top + 25, HudColors.DIVIDER);
        int shimmerPos = (int) ((System.currentTimeMillis() / 14L) % (GUI_W + 40)) - 20;
        int shX1 = Math.max(left + 3, left + shimmerPos);
        int shX2 = Math.min(left + GUI_W - 3, left + shimmerPos + 28);
        if (shX2 > shX1) {
            AbstractGui.fill(ms, shX1, top + 24, shX2, top + 25, 0xAAFFD700);
        }

        HudColors.drawIcon(ms, HudColors.ICON_STAR, left + 8, top + 7, 12);
        this.font.drawShadow(ms, "BINGO MALUS", left + 23, top + 9, HudColors.GOLD_TEXT);

        List<ITextComponent> pendingTooltip = null;

        if (activeTab == TAB_OVERVIEW) {
            pendingTooltip = renderOverviewTab(ms, state, mouseX, mouseY);
        } else if (activeTab == TAB_DEFIS) {
            renderDefisTab(ms, state, mouseX, mouseY, partialTicks);
        } else if (activeTab == TAB_MALUS) {
            renderMalusTab(ms, state, mouseX, mouseY, partialTicks);
        }

        // Pied de page
        int footY = top + GUI_H - 19;
        AbstractGui.fill(ms, left + 3, footY - 1, left + GUI_W - 3, footY, HudColors.DIVIDER);
        AbstractGui.fill(ms, left + 3, footY, left + GUI_W - 3, top + GUI_H - 3, 0xCC0C0D12);

        String cTitle = state.currentChallenge != null ? BingoLang.challengeTitle(state.currentChallenge) : BingoLang.t("bingomalus.menu.none");
        String mTitle = state.currentMalus != null ? BingoLang.malusName(state.currentMalus) : BingoLang.t("bingomalus.menu.none");
        String footLeft = BingoLang.t("bingomalus.menu.footer_left",
                HudColors.trimToWidth(this.font, cTitle, 90),
                HudColors.trimToWidth(this.font, mTitle, 80));
        this.font.drawShadow(ms, footLeft, left + 9, footY + 5, HudColors.MUTED_TEXT);

        String footRight = BingoLang.t("bingomalus.menu.footer_close");
        this.font.drawShadow(ms, footRight, left + GUI_W - 9 - this.font.width(footRight), footY + 5, HudColors.GOLD_TEXT);

        super.render(ms, mouseX, mouseY, partialTicks);

        if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
            this.renderComponentTooltip(ms, pendingTooltip, mouseX, mouseY);
        }
    }

    private List<ITextComponent> renderOverviewTab(MatrixStack ms, ClientBingoState state, int mouseX, int mouseY) {
        List<ITextComponent> tooltip = null;

        int colLeftX = left + 8;
        int colLeftW = 202;
        int colRightX = left + 216;
        int colRightW = 144;

        // ─── 1. Grille / Historique des manches (5x2) ───
        int histY = top + 28;
        int histH = 88;
        HudColors.drawTexturedPanel(ms, colLeftX, histY, colLeftW, histH, HudColors.PANEL_SLATE_U);
        AbstractGui.fill(ms, colLeftX + 3, histY + 3, colLeftX + colLeftW - 3, histY + 15, 0xCC1E222E);
        HudColors.drawIcon(ms, HudColors.ICON_TARGET, colLeftX + 6, histY + 4, 9);
        this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.history_header"), colLeftX + 18, histY + 5, 0xFFE2E8F0);

        int slotSize = 28;
        int gapX = 9;
        int gapY = 6;
        int startGridX = colLeftX + 12;
        int startGridY = histY + 20;

        for (int i = 0; i < 10; i++) {
            int col = i % 5;
            int row = i / 5;
            int sx = startGridX + col * (slotSize + gapX);
            int sy = startGridY + row * (slotSize + gapY);

            RoundHistoryEntry entry = i < state.history.size() ? state.history.get(i) : null;
            boolean hovered = mouseX >= sx && mouseX < sx + slotSize && mouseY >= sy && mouseY < sy + slotSize;
            boolean goldSlot = (entry != null && entry.status == RoundHistoryEntry.STATUS_ACTIVE) || (hovered && entry != null);

            HudColors.drawSlot28(ms, sx, sy, goldSlot);

            boolean isActiveEntry = entry != null && entry.status == RoundHistoryEntry.STATUS_ACTIVE;
            if (isActiveEntry) {
                double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 190.0);
                int glowA = (int) (75 + pulse * 140);
                HudColors.drawBorderOnly(ms, sx - 1, sy - 1, slotSize + 2, slotSize + 2, (glowA << 24) | 0xFFD700);
            }

            if (entry != null) {
                ItemStack stack = HudColors.resolveIconStack(entry.challengeIconId);
                float bob = isActiveEntry ? (float) Math.sin(System.currentTimeMillis() / 280.0) * 1.2F : 0.0F;
                HudColors.drawScaledItem(stack, sx + 6, sy + 6 + bob, 1.0F);

                // Badge icône pixel-art coin bas-droit (Check / Cross / ?)
                int badgeIcon = entry.status == RoundHistoryEntry.STATUS_FOUND ? HudColors.ICON_CHECK
                        : (entry.status == RoundHistoryEntry.STATUS_FAILED ? HudColors.ICON_CROSS : HudColors.ICON_ACTIVE);
                HudColors.drawIcon(ms, badgeIcon, sx + slotSize - 10, sy + slotSize - 10, 9);

                if (hovered) {
                    tooltip = new ArrayList<ITextComponent>();
                    tooltip.add(new StringTextComponent(TextFormatting.GOLD + entry.challengeTitle));
                    if (entry.status == RoundHistoryEntry.STATUS_FOUND) {
                        tooltip.add(new StringTextComponent(TextFormatting.GREEN + BingoLang.t("bingomalus.menu.tooltip_round_won", entry.roundNumber, entry.winnerName)));
                        tooltip.add(new StringTextComponent(TextFormatting.RED + BingoLang.t("bingomalus.menu.tooltip_malus_label", entry.malusName)));
                        tooltip.add(new StringTextComponent(TextFormatting.GRAY + BingoLang.t("bingomalus.menu.tooltip_time", HudColors.formatTime(entry.elapsedSeconds))));
                    } else if (entry.status == RoundHistoryEntry.STATUS_FAILED) {
                        tooltip.add(new StringTextComponent(TextFormatting.RED + BingoLang.t("bingomalus.menu.tooltip_round_failed", entry.roundNumber)));
                        tooltip.add(new StringTextComponent(TextFormatting.RED + BingoLang.t("bingomalus.menu.tooltip_malus_label", entry.malusName)));
                    } else {
                        tooltip.add(new StringTextComponent(TextFormatting.YELLOW + BingoLang.t("bingomalus.menu.tooltip_round_active", entry.roundNumber)));
                        tooltip.add(new StringTextComponent(TextFormatting.RED + BingoLang.t("bingomalus.menu.tooltip_malus_active", entry.malusName)));
                    }
                }
            } else {
                this.font.drawShadow(ms, "#" + (i + 1), sx + 3, sy + 3, 0xFF4B5563);
            }
        }

        // ─── 2. Statut des joueurs ───
        int plY = histY + histH + 6;
        int plH = 82;
        HudColors.drawTexturedPanel(ms, colLeftX, plY, colLeftW, plH, HudColors.PANEL_SLATE_U);
        AbstractGui.fill(ms, colLeftX + 3, plY + 3, colLeftX + colLeftW - 3, plY + 15, 0xCC1E222E);
        HudColors.drawIcon(ms, HudColors.ICON_CROWN, colLeftX + 6, plY + 4, 9);
        this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.players_header"), colLeftX + 18, plY + 5, 0xFFE2E8F0);
        String goalHdr = BingoLang.t("bingomalus.menu.goal_short", state.targetScore);
        this.font.drawShadow(ms, goalHdr, colLeftX + colLeftW - 7 - this.font.width(goalHdr), plY + 5, HudColors.GOLD_ACCENT);

        UUID selfId = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getUUID() : null;
        int maxPlayers = Math.min(5, state.players.size());
        for (int i = 0; i < maxPlayers; i++) {
            PlayerStatusSnapshot p = state.players.get(i);
            int ry = plY + 18 + i * 12;
            boolean isMe = selfId != null && selfId.equals(p.uuid);
            AbstractGui.fill(ms, colLeftX + 5, ry, colLeftX + colLeftW - 5, ry + 11,
                    isMe ? 0x33EAB308 : 0xAA191C26);

            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, p.name, 62), colLeftX + 8, ry + 2, HudColors.WHITE_TEXT);

            int stCol = p.statusCode == PlayerStatusSnapshot.STATUS_MALUS ? HudColors.RED_SOFT_TEXT
                    : (p.statusCode == PlayerStatusSnapshot.STATUS_DEAD ? HudColors.RED_TEXT : HudColors.GREEN_OK);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, BingoLang.playerStatus(p.statusText), 92), colLeftX + 74, ry + 2, stCol);

            String sc = p.score + "/" + state.targetScore;
            this.font.drawShadow(ms, sc, colLeftX + colLeftW - 8 - this.font.width(sc), ry + 2, HudColors.GOLD_TEXT);
        }
        if (state.players.isEmpty()) {
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.waiting_players"), colLeftX + 8, plY + 22, HudColors.MUTED_TEXT);
        }

        // ─── 3. Colonne Droite : Catalogue des Malus actifs ───
        int malY = top + 28;
        int malH = 176;
        HudColors.drawTexturedPanel(ms, colRightX, malY, colRightW, malH, HudColors.PANEL_SLATE_U);
        AbstractGui.fill(ms, colRightX + 3, malY + 3, colRightX + colRightW - 3, malY + 15, 0xCC2A151C);

        List<MalusDefinition> activeMaluses = new ArrayList<MalusDefinition>();
        for (MalusDefinition m : state.malusPool) {
            if (m.enabled) activeMaluses.add(m);
        }
        HudColors.drawIcon(ms, HudColors.ICON_SKULL, colRightX + 6, malY + 4, 9);
        this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.malus_catalog", activeMaluses.size()), colRightX + 18, malY + 5, HudColors.RED_SOFT_TEXT);

        int showM = Math.min(5, Math.max(0, activeMaluses.size() - overviewMalusScroll));
        for (int i = 0; i < showM; i++) {
            MalusDefinition m = activeMaluses.get(overviewMalusScroll + i);
            int my = malY + 18 + i * 31;
            int mh = 28;
            boolean hovered = mouseX >= colRightX + 5 && mouseX < colRightX + colRightW - 5
                    && mouseY >= my && mouseY < my + mh;

            AbstractGui.fill(ms, colRightX + 5, my, colRightX + colRightW - 5, my + mh,
                    hovered ? 0xDD3E1520 : 0xDD1E151B);
            HudColors.drawBorderOnly(ms, colRightX + 5, my, colRightW - 10, mh,
                    hovered ? HudColors.RED_TEXT : 0xFF3A1E2B);

            HudColors.drawSlot20(ms, colRightX + 8, my + 4);
            HudColors.drawScaledItem(HudColors.resolveIconStack(m.iconItemId), colRightX + 10, my + 6, 1.0F);

            String dur = BingoLang.durationBadge(m);
            String mName = BingoLang.malusName(m);
            String mDesc = BingoLang.malusDesc(m);
            int durW = this.font.width(dur);
            this.font.drawShadow(ms, dur, colRightX + colRightW - 9 - durW, my + 4, HudColors.GOLD_TEXT);

            int nameW = colRightW - 44 - durW;
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, mName, nameW), colRightX + 31, my + 4, HudColors.RED_SOFT_TEXT);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, mDesc, colRightW - 42),
                    colRightX + 31, my + 15, HudColors.MUTED_TEXT);

            if (hovered) {
                tooltip = new ArrayList<ITextComponent>();
                tooltip.add(new StringTextComponent(TextFormatting.RED + mName));
                tooltip.add(new StringTextComponent(TextFormatting.GRAY + BingoLang.t("bingomalus.menu.tooltip_category", BingoLang.categoryName(m.category), dur)));
                if (!mDesc.isEmpty()) {
                    tooltip.add(new StringTextComponent(TextFormatting.WHITE + mDesc));
                }
                if (!m.param.isEmpty()) {
                    tooltip.add(new StringTextComponent(TextFormatting.DARK_GRAY + BingoLang.t("bingomalus.menu.tooltip_param", m.param)));
                }
            }
        }

        return tooltip;
    }

    private void renderDefisTab(MatrixStack ms, ClientBingoState state, int mouseX, int mouseY, float partialTicks) {
        int listX = left + 8;
        int listY = top + 28;
        int listW = state.localPlayerIsOp ? 204 : (GUI_W - 16);
        int listH = 176;
        HudColors.drawTexturedPanel(ms, listX, listY, listW, listH, HudColors.PANEL_SLATE_U);
        AbstractGui.fill(ms, listX + 3, listY + 3, listX + listW - 3, listY + 15, 0xCC1E222E);
        HudColors.drawIcon(ms, HudColors.ICON_TARGET, listX + 6, listY + 4, 9);
        this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.challenges_pool", state.challengePool.size()), listX + 18, listY + 5, HudColors.GREEN_OK);

        int visible = Math.min(5, Math.max(0, state.challengePool.size() - defiScrollOffset));
        for (int i = 0; i < visible; i++) {
            ChallengeDefinition def = state.challengePool.get(defiScrollOffset + i);
            int ry = listY + 18 + i * 27;
            AbstractGui.fill(ms, listX + 5, ry, listX + listW - 5, ry + 24, def.enabled ? 0xDD181C26 : 0x77101218);
            if (def.custom) {
                AbstractGui.fill(ms, listX + 5, ry, listX + 7, ry + 24, 0xFFA855F7);
            }
            HudColors.drawSlot20(ms, listX + 9, ry + 2);
            HudColors.drawScaledItem(HudColors.resolveIconStack(def.iconItemId), listX + 11, ry + 4, 1.0F);

            int textMax = state.localPlayerIsOp ? (listW - 84) : (listW - 42);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, BingoLang.challengeTitle(def), textMax),
                    listX + 32, ry + 3, def.enabled ? HudColors.WHITE_TEXT : HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, "[" + def.type.getShortLabel() + "] " + def.targetId + " x" + def.count, textMax),
                    listX + 32, ry + 13, HudColors.MUTED_TEXT);
        }

        if (state.localPlayerIsOp) {
            int fx = left + 218;
            int fy = top + 28;
            int fw = 142;
            int fh = 176;
            HudColors.drawTexturedPanel(ms, fx, fy, fw, fh, HudColors.PANEL_SLATE_U);
            AbstractGui.fill(ms, fx + 3, fy + 3, fx + fw - 3, fy + 15, 0xCC1E222E);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.new_challenge_op"), fx + 7, fy + 5, HudColors.GOLD_TEXT);

            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_display_name"), fx + 6, fy + 40, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_target_id"), fx + 6, fy + 70, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_qty"), fx + fw - 34, fy + 70, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_saved_in"), fx + 6, fy + 104, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, "config/bingomalus/", fx + 6, fy + 115, 0xFF93C5FD);
            this.font.drawShadow(ms, "defis.json", fx + 6, fy + 125, 0xFF93C5FD);

            if (defiNameField != null) defiNameField.render(ms, mouseX, mouseY, partialTicks);
            if (defiTargetField != null) defiTargetField.render(ms, mouseX, mouseY, partialTicks);
            if (defiCountField != null) defiCountField.render(ms, mouseX, mouseY, partialTicks);
        }
    }

    private void renderMalusTab(MatrixStack ms, ClientBingoState state, int mouseX, int mouseY, float partialTicks) {
        int listX = left + 8;
        int listY = top + 28;
        int listW = state.localPlayerIsOp ? 204 : (GUI_W - 16);
        int listH = 176;
        HudColors.drawTexturedPanel(ms, listX, listY, listW, listH, HudColors.PANEL_SLATE_U);
        AbstractGui.fill(ms, listX + 3, listY + 3, listX + listW - 3, listY + 15, 0xCC2A151C);
        HudColors.drawIcon(ms, HudColors.ICON_SKULL, listX + 6, listY + 4, 9);
        this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.malus_pool", state.malusPool.size()), listX + 18, listY + 5, HudColors.RED_TEXT);

        int visible = Math.min(5, Math.max(0, state.malusPool.size() - malusScrollOffset));
        for (int i = 0; i < visible; i++) {
            MalusDefinition def = state.malusPool.get(malusScrollOffset + i);
            int ry = listY + 18 + i * 27;
            AbstractGui.fill(ms, listX + 5, ry, listX + listW - 5, ry + 24, def.enabled ? 0xDD24161D : 0x77101218);
            if (def.custom) {
                AbstractGui.fill(ms, listX + 5, ry, listX + 7, ry + 24, 0xFFA855F7);
            }
            HudColors.drawSlot20(ms, listX + 9, ry + 2);
            HudColors.drawScaledItem(HudColors.resolveIconStack(def.iconItemId), listX + 11, ry + 4, 1.0F);

            int textMax = state.localPlayerIsOp ? (listW - 84) : (listW - 42);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, BingoLang.malusName(def), textMax),
                    listX + 32, ry + 3, def.enabled ? HudColors.RED_SOFT_TEXT : HudColors.MUTED_TEXT);
            String mDesc = BingoLang.malusDesc(def);
            String detail = state.localPlayerIsOp
                    ? def.param
                    : (mDesc != null && !mDesc.isEmpty() ? mDesc : def.param);
            this.font.drawShadow(ms, HudColors.trimToWidth(this.font, "[" + def.category.getShortLabel() + " " + BingoLang.durationBadge(def) + "] " + detail, textMax),
                    listX + 32, ry + 13, HudColors.MUTED_TEXT);
        }

        if (state.localPlayerIsOp) {
            int fx = left + 218;
            int fy = top + 28;
            int fw = 142;
            int fh = 176;
            HudColors.drawTexturedPanel(ms, fx, fy, fw, fh, HudColors.PANEL_SLATE_U);
            AbstractGui.fill(ms, fx + 3, fy + 3, fx + fw - 3, fy + 15, 0xCC2A151C);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.new_malus_op"), fx + 7, fy + 5, HudColors.RED_TEXT);

            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_display_name"), fx + 6, fy + 40, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_param_rule"), fx + 6, fy + 70, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.field_dur"), fx + fw - 34, fy + 70, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, BingoLang.t("bingomalus.menu.hint_full_round"), fx + 6, fy + 104, 0xFF93C5FD);
            this.font.drawShadow(ms, "RULE: NO_JUMP, FORBID_ITEM:", fx + 6, fy + 116, HudColors.MUTED_TEXT);
            this.font.drawShadow(ms, "CMD: {player} {x} {y} {z}", fx + 6, fy + 126, HudColors.MUTED_TEXT);

            if (malusNameField != null) malusNameField.render(ms, mouseX, mouseY, partialTicks);
            if (malusParamField != null) malusParamField.render(ms, mouseX, mouseY, partialTicks);
            if (malusDurationField != null) malusDurationField.render(ms, mouseX, mouseY, partialTicks);
        }
    }
}
