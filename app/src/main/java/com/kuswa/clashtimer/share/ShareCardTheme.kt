package com.kuswa.clashtimer.share

import android.graphics.Color

internal enum class RibbonTone(
    val top: Int,
    val mid: Int,
    val bottom: Int,
    val lipDark: Int,
    val outline: Int,
    val textColor: Int,
) {
    CRIMSON(
        top = 0xFFFF6D5E.toInt(),
        mid = 0xFFE03428.toInt(),
        bottom = 0xFFB81B14.toInt(),
        lipDark = 0xFF7D0D08.toInt(),
        outline = 0xFF2E0705.toInt(),
        textColor = Color.WHITE,
    ),
    GOLD(
        top = 0xFFFFE47A.toInt(),
        mid = 0xFFF5B222.toInt(),
        bottom = 0xFFCF7E08.toInt(),
        lipDark = 0xFF8C4E03.toInt(),
        outline = 0xFF331902.toInt(),
        textColor = 0xFFFFFDF4.toInt(),
    ),
    EMERALD(
        top = 0xFF93E85E.toInt(),
        mid = 0xFF54B828.toInt(),
        bottom = 0xFF368814.toInt(),
        lipDark = 0xFF1F5707.toInt(),
        outline = 0xFF102A04.toInt(),
        textColor = Color.WHITE,
    ),
    ROYAL_BLUE(
        top = 0xFF74C2FF.toInt(),
        mid = 0xFF3484E3.toInt(),
        bottom = 0xFF1A57AD.toInt(),
        lipDark = 0xFF0E346E.toInt(),
        outline = 0xFF081A38.toInt(),
        textColor = Color.WHITE,
    ),
    ELIXIR(
        top = 0xFFE38BFF.toInt(),
        mid = 0xFFA842E6.toInt(),
        bottom = 0xFF791DB8.toInt(),
        lipDark = 0xFF4A0D75.toInt(),
        outline = 0xFF230538.toInt(),
        textColor = Color.WHITE,
    ),
    BRONZE(
        top = 0xFFB48758.toInt(),
        mid = 0xFF7E5530.toInt(),
        bottom = 0xFF55361B.toInt(),
        lipDark = 0xFF36200E.toInt(),
        outline = 0xFF1A0E06.toInt(),
        textColor = 0xFFFFF4DC.toInt(),
    ),
}

internal object ShareCardTheme {
    const val POSTER_WIDTH = 1080
    const val OUTER_PAD = 44f
    const val CONTENT_WIDTH = POSTER_WIDTH - OUTER_PAD * 2
    const val FOOTER_HEIGHT = 386f

    const val GITHUB_REPO_URL = ShareImageExporter.CCBUDDY_GITHUB_URL
    const val GITHUB_REPO_DISPLAY = ShareImageExporter.CCBUDDY_GITHUB_DISPLAY

    // Outer Board & Double-Beveled Metallic Gold Frame
    const val BOARD_TOP = 0xFF1D1612.toInt()
    const val BOARD_MID = 0xFF291F18.toInt()
    const val BOARD_BOTTOM = 0xFF17110E.toInt()

    const val FRAME_GOLD_BRIGHT = 0xFFFFE37E.toInt()
    const val FRAME_GOLD_MID = 0xFFD69824.toInt()
    const val FRAME_GOLD_DARK = 0xFF784B10.toInt()
    const val FRAME_INNER_SEAM = 0xFF120B07.toInt()

    // Warm Parchment Plaques (Classic Clash Clan / War / Profile UI)
    const val PARCHMENT_TOP = 0xFFF8EED8.toInt()
    const val PARCHMENT_BOTTOM = 0xFFECDAB6.toInt()
    const val PARCHMENT_BEZEL_WOOD = 0xFF5D3E24.toInt()
    const val PARCHMENT_BEZEL_SHADOW = 0xFF3A2414.toInt()
    const val PARCHMENT_BEVEL_LIGHT = 0xFFFFF9EC.toInt()

    // Sunken Ivory Item Slots
    const val SLOT_IVORY = 0xFFFFF9EC.toInt()
    const val SLOT_IVORY_BORDER = 0xFFD6C098.toInt()
    const val SLOT_IVORY_BOTTOM_RIM = 0xFFE4CFA9.toInt()

    // Highlighted Sunlit Gold Slot (Our Clan / Top Bonus)
    const val SLOT_GOLD_TOP = 0xFFFFF2C2.toInt()
    const val SLOT_GOLD_BOTTOM = 0xFFF4D67B.toInt()
    const val SLOT_GOLD_BORDER = 0xFFC98412.toInt()

    // Deep Espresso Ink
    const val INK_PRIMARY = 0xFF2A1A10.toInt()
    const val INK_SECONDARY = 0xFF6B5138.toInt()
    const val INK_MUTED = 0xFF8C7257.toInt()

    // Legend Twilight Centerpiece & Dark Stage Tablets
    const val LEGEND_BG_TOP = 0xFF221436.toInt()
    const val LEGEND_BG_BOTTOM = 0xFF170D26.toInt()
    const val LEGEND_BORDER_ELIXIR = 0xFFB474FF.toInt()
    const val LEGEND_BORDER_GOLD = 0xFFF6C851.toInt()

    // Dark Battle Arena Plates (War VS / Hero Roster Frames)
    const val ARENA_BLUE_TOP = 0xFF1D355C.toInt()
    const val ARENA_BLUE_BOTTOM = 0xFF12213B.toInt()
    const val ARENA_BLUE_BORDER = 0xFF5FA8FF.toInt()

    const val ARENA_CRIMSON_TOP = 0xFF471C1E.toInt()
    const val ARENA_CRIMSON_BOTTOM = 0xFF2B1012.toInt()
    const val ARENA_CRIMSON_BORDER = 0xFFFF685B.toInt()

    const val DARK_OAK_TRACK = 0xFF2E2016.toInt()
    const val DARK_OAK_BORDER = 0xFF4F3725.toInt()

    // Semantic Accent Colors
    const val GOLD_BRIGHT = 0xFFFFE574.toInt()
    const val GOLD_MID = 0xFFF5B727.toInt()
    const val EMERALD_BRIGHT = 0xFF7BE848.toInt()
    const val EMERALD_TEXT = 0xFF266E10.toInt()
    const val CRIMSON_BRIGHT = 0xFFFF5A4E.toInt()
    const val CRIMSON_TEXT = 0xFFA81A14.toInt()
    const val ROYAL_BLUE_TEXT = 0xFF1B57A8.toInt()
    const val ELIXIR_TEXT = 0xFF7A24B5.toInt()

    // Text Shadow & Outline
    const val TEXT_STROKE_DARK = 0xFF1B0F08.toInt()
    const val TEXT_SHADOW_DARK = 0xCC120905.toInt()

    // Bundled share_art/ keys (inside app/src/main/assets/share_art/)
    const val ART_BG_WAR = "bg_war_clash"
    const val ART_BG_VILLAGE = "bg_village_chief"
    const val ART_BG_CWL = "bg_cwl_championship"
    const val ART_BG_LEGEND = "bg_legend_arena"
    const val ART_BG_TACTICS = "bg_tactics_scroll"

    const val ART_VS_CLASH = "emblem_vs_clash"
    const val ART_STAR_GOLD = "star_gold_3d"
    const val ART_STAR_EMPTY = "star_empty_3d"
    const val ART_CROWN_GOLD = "emblem_crown_gold"
    const val ART_CORNER_GOLD = "frame_corner_gold"
    const val ART_QR_GITHUB = "qr_github_repo"
}
