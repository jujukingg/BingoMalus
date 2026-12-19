package com.bingomalus.client.gui;

import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;

/**
 * Client-side localization helper (en_us / fr_fr) with graceful fallback for custom JSON entries.
 */
@OnlyIn(Dist.CLIENT)
public final class BingoLang {

    private BingoLang() {
    }

    public static String t(String key, Object... args) {
        return I18n.get(key, args);
    }

    public static String resolve(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        if (raw.startsWith("bingomalus.") && I18n.exists(raw)) {
            return I18n.get(raw);
        }
        return raw;
    }

    public static String challengeTitle(ChallengeDefinition def) {
        if (def == null) {
            return I18n.get("bingomalus.menu.none");
        }
        if (!def.custom && def.id != null) {
            if (def.id.startsWith("surv_") && def.targetId != null) {
                ResourceLocation rl = ResourceLocation.tryParse(def.targetId);
                Item item = rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
                if (item != null && item != Items.AIR) {
                    return I18n.get(item.getDescriptionId());
                }
            }
            String key = "bingomalus.challenge." + def.id;
            if (I18n.exists(key)) {
                return I18n.get(key);
            }
        }
        return def.title != null ? def.title : "";
    }

    public static String malusName(MalusDefinition def) {
        if (def == null) {
            return I18n.get("bingomalus.menu.none");
        }
        if (!def.custom && def.id != null) {
            String key = "bingomalus.malus." + def.id + ".name";
            if (I18n.exists(key)) {
                return I18n.get(key);
            }
        }
        return def.name != null ? def.name : "";
    }

    public static String malusDesc(MalusDefinition def) {
        if (def == null) {
            return "";
        }
        if (!def.custom && def.id != null) {
            String key = "bingomalus.malus." + def.id + ".desc";
            if (I18n.exists(key)) {
                return I18n.get(key);
            }
        }
        return def.description != null ? def.description : "";
    }

    public static String durationBadge(MalusDefinition def) {
        if (def == null) {
            return "";
        }
        if (def.durationSeconds > 0) {
            return def.durationSeconds + "s";
        }
        if (def.category != null && def.category.isContinuous()) {
            return I18n.get("bingomalus.badge.round");
        }
        if (def.category == MalusCategory.AMBUSH) {
            return I18n.get("bingomalus.badge.mob");
        }
        if (def.category == MalusCategory.TRAP) {
            return I18n.get("bingomalus.badge.trap");
        }
        return I18n.get("bingomalus.badge.inst");
    }

    public static String categoryName(MalusCategory cat) {
        if (cat == null) {
            return "";
        }
        String key = "bingomalus.category." + cat.name().toLowerCase(Locale.ROOT);
        return I18n.exists(key) ? I18n.get(key) : cat.getDisplayName();
    }

    public static String playerStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isEmpty()) {
            return "";
        }
        if (rawStatus.startsWith("bingomalus.") && I18n.exists(rawStatus)) {
            return I18n.get(rawStatus);
        }
        return rawStatus;
    }
}
