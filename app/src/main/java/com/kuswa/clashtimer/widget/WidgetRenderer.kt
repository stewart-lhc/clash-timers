package com.kuswa.clashtimer.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.util.LruCache
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import com.kuswa.clashtimer.MainActivity
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.Finish
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.sync.SyncActivity
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Maps one or more [WidgetModel]s onto the unified scrollable layout `widget_root_scrollable.xml`. */
class WidgetRenderer(private val context: Context) {

    private val pkg = context.packageName
    private val icons = WidgetIcons.get(context)
    private val density = context.resources.displayMetrics.density

    fun render(
        model: WidgetModel,
        @Suppress("UNUSED_PARAMETER") liveCountdown: Boolean,
        @Suppress("UNUSED_PARAMETER") options: Bundle?,
        @Suppress("UNUSED_PARAMETER") style: CountdownStyle = CountdownStyle.TIME_LEFT,
        config: WidgetConfig = WidgetConfig(0),
    ): RemoteViews = renderSingleWithSwitcher(model, config, availableCount = 1)

    fun renderSingleWithSwitcher(
        model: WidgetModel,
        config: WidgetConfig = WidgetConfig(0),
        availableCount: Int = 1,
    ): RemoteViews {
        val wid = config.widgetId
        val strings = model.strings
        val panelBg = when (config.themeStyle) {
            WidgetThemeStyle.DARK_SLATE -> R.drawable.widget_panel_dark
            WidgetThemeStyle.COMPACT_TOP3 -> R.drawable.widget_panel_compact
            WidgetThemeStyle.CLASSIC_WOOD -> R.drawable.widget_panel
        }
        val rv = RemoteViews(pkg, R.layout.widget_root_scrollable)
        rv.setInt(R.id.panel, "setBackgroundResource", panelBg)
        val sync = syncIntent()
        val openApp = openAppIntent(wid)
        val headerAction = if (availableCount > 1) openAccountPickerIntent(wid) else openApp
        rv.setOnClickPendingIntent(R.id.header_title_group, headerAction)
        rv.setOnClickPendingIntent(R.id.open_app_button, openApp)
        rv.setOnClickPendingIntent(R.id.sync_button, sync)
        rv.setTextViewText(R.id.open_app_text, context.getString(R.string.widget_open_app_btn))
        rv.setTextViewText(R.id.sync_text, context.getString(R.string.widget_sync_btn))
        rv.setTextViewText(R.id.empty_hint, context.getString(R.string.widget_empty_hint))
        rv.setTextViewText(R.id.who, title(model, showDropdownChevron = availableCount > 1))

        if (!model.hasData) {
            rv.setViewVisibility(R.id.header_sub, View.GONE)
            rv.setViewVisibility(R.id.idle_badge, View.GONE)
            rv.setViewVisibility(R.id.widget_list, View.GONE)
            rv.setViewVisibility(R.id.footer, View.GONE)
            rv.setViewVisibility(R.id.empty, View.VISIBLE)
            rv.setOnClickPendingIntent(R.id.empty, sync)
            rv.setTextViewText(R.id.empty_text, if (model.syncFailed) strings.syncFailed else strings.noData)
            return rv
        }

        rv.setViewVisibility(R.id.empty, View.GONE)
        rv.setViewVisibility(R.id.widget_list, View.VISIBLE)
        rv.setViewVisibility(R.id.footer, View.VISIBLE)

        val subText = model.exportedAt?.let { formatUpdateLabel(it, multi = false, strings = strings) }
        if (subText != null) {
            rv.setViewVisibility(R.id.header_sub, View.VISIBLE)
            rv.setTextViewText(R.id.header_sub, subText)
        } else {
            rv.setViewVisibility(R.id.header_sub, View.GONE)
        }

        val idleCount = model.idleBuildersCount
        rv.setViewVisibility(R.id.idle_badge, if (idleCount > 0) View.VISIBLE else View.GONE)
        if (idleCount > 0) {
            rv.setTextViewText(R.id.idle_badge, strings.freeBadge(idleCount))
        }

        rv.setTextViewText(R.id.foot_line1, model.footerLeft.firstOrNull()?.text ?: "")
        rv.setTextViewText(R.id.foot_right, model.footerRight)

        @Suppress("DEPRECATION")
        rv.setRemoteAdapter(R.id.widget_list, ClashWidgetListService.serviceIntent(context, wid))
        rv.setPendingIntentTemplate(R.id.widget_list, tapTemplateIntent(wid))
        return rv
    }

    fun renderRow(
        model: WidgetRow,
        compact: Boolean,
        live: Boolean,
        style: CountdownStyle,
        nowMs: Long,
        elapsed: Long,
        widgetId: Int = 0,
        useFillInIntent: Boolean = false,
        accountTag: String? = null,
    ): RemoteViews {
        // The model already marks a row done Finish.GRACE_SEC early. This also covers a model built a
        // moment before this render, so a chronometer is never started at or past its finish.
        val row = if (model.kind == RowKind.RUNNING && model.finishAt != null && Finish.isDone(model.finishAt, nowMs / 1000)) {
            model.copy(kind = RowKind.COMPLETED, button = RowButton.NONE, remaining = 0, progress = 1f)
        } else {
            model
        }
        val v =RemoteViews(pkg, if (compact) R.layout.widget_row_compact else R.layout.widget_row)
        val iconPx = ((if (compact) 20 else 24) * density).roundToInt()

        val icon = row.iconIds.firstNotNullOfOrNull { icons.bitmap(it.toString(), iconPx) }
        if (icon != null) {
            v.setImageViewBitmap(R.id.row_icon, icon)
        } else {
            // No icon file (e.g. a new TH19 item): a generic category icon, not initials (plan 1.1 §4).
            v.setImageViewResource(R.id.row_icon, fallbackDrawable(row.fallbackIcon))
        }
        v.setViewVisibility(R.id.row_icon, View.VISIBLE)
        v.setViewVisibility(R.id.row_initials, View.GONE)

        if (row.goblin) {
            v.setViewVisibility(R.id.row_goblin, View.VISIBLE)
            v.setTextViewText(R.id.row_goblin_text, row.strings.goblinTag)
            val goblinBmp = icons.bitmap("goblin", (11 * density).roundToInt())
            if (goblinBmp != null) {
                v.setImageViewBitmap(R.id.row_goblin_icon, goblinBmp)
                v.setViewVisibility(R.id.row_goblin_icon, View.VISIBLE)
            } else {
                v.setViewVisibility(R.id.row_goblin_icon, View.GONE)
            }
        } else {
            v.setViewVisibility(R.id.row_goblin, View.GONE)
            v.setViewVisibility(R.id.row_goblin_icon, View.GONE)
        }
        v.setTextViewText(R.id.row_name, row.name)
        // Finished rows show just the name (e.g. "Inferno Tower   Completed ✓").
        val level = row.levelText?.takeIf { row.kind == RowKind.RUNNING }
        v.setViewVisibility(R.id.row_arrow, if (level != null && row.showArrow) View.VISIBLE else View.GONE)
        if (level != null) {
            v.setViewVisibility(R.id.row_level, View.VISIBLE)
            v.setTextViewText(R.id.row_level, level)
        } else {
            v.setViewVisibility(R.id.row_level, View.GONE)
        }

        when (row.kind) {
            RowKind.RUNNING -> {
                val pct = (row.progress * 1000).roundToInt()
                val waste = row.wasteWarning
                v.setViewVisibility(R.id.row_check, View.GONE)
                if (waste != null) {
                    v.setInt(R.id.row, "setBackgroundResource", R.drawable.row_slot_warn)
                    v.setViewVisibility(R.id.row_fill, View.GONE)
                    v.setViewVisibility(R.id.row_fill_warn, View.VISIBLE)
                    v.setProgressBar(R.id.row_fill_warn, 1000, pct, false)
                    v.setViewVisibility(R.id.row_waste_badge, View.VISIBLE)
                    v.setTextViewText(R.id.row_waste_badge, waste.badgeText)
                } else {
                    v.setInt(R.id.row, "setBackgroundResource", R.drawable.row_slot)
                    v.setViewVisibility(R.id.row_fill, View.VISIBLE)
                    v.setProgressBar(R.id.row_fill, 1000, pct, false)
                    v.setViewVisibility(R.id.row_fill_warn, View.GONE)
                    v.setViewVisibility(R.id.row_waste_badge, View.GONE)
                }
                v.setViewVisibility(R.id.row_clock, View.VISIBLE)
                val clockBmp = icons.bitmap("clock", (12 * density).roundToInt())
                if (clockBmp != null) {
                    v.setImageViewBitmap(R.id.row_clock, clockBmp)
                } else {
                    v.setImageViewResource(R.id.row_clock, R.drawable.ic_clock)
                }
                // Ticking seconds only for "Time left"; finish times are static text (no seconds).
                val ticking = live && style == CountdownStyle.TIME_LEFT
                val segment = if (ticking) row.finishAt?.let { Countdown.segment(it, nowMs) } else null
                if (segment != null) {
                    v.setViewVisibility(R.id.row_chrono, View.VISIBLE)
                    v.setViewVisibility(R.id.row_text, View.GONE)
                    v.setChronometer(R.id.row_chrono, elapsed + segment.chronometerMs, segment.format, true)
                    v.setChronometerCountDown(R.id.row_chrono, true)
                } else {
                    v.setChronometer(R.id.row_chrono, elapsed, null, false)
                    v.setViewVisibility(R.id.row_chrono, View.GONE)
                    v.setViewVisibility(R.id.row_text, View.VISIBLE)
                    v.setTextViewText(R.id.row_text, row.statusText(style))
                }
            }
            RowKind.COMPLETED, RowKind.IDLE -> {
                v.setViewVisibility(R.id.row_fill, View.GONE)
                v.setViewVisibility(R.id.row_fill_warn, View.GONE)
                v.setViewVisibility(R.id.row_waste_badge, View.GONE)
                v.setInt(R.id.row, "setBackgroundResource", R.drawable.row_done)
                v.setViewVisibility(R.id.row_clock, View.GONE)
                v.setChronometer(R.id.row_chrono, elapsed, null, false)
                v.setViewVisibility(R.id.row_chrono, View.GONE)
                v.setViewVisibility(R.id.row_text, View.VISIBLE)
                v.setTextViewText(R.id.row_text, row.staticStatus)
                v.setViewVisibility(R.id.row_check, if (row.kind == RowKind.COMPLETED) View.VISIBLE else View.GONE)
            }
        }

        if (row.button != RowButton.NONE && row.jobKey != null) {
            if (useFillInIntent) {
                v.setOnClickFillInIntent(R.id.row_btn, tapFillInIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            } else {
                v.setOnClickPendingIntent(R.id.row_btn, tapIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            }
        } else if (useFillInIntent) {
            v.setOnClickFillInIntent(R.id.row_btn, Intent())
        }
        v.setViewVisibility(
            R.id.row_recurrent,
            if (row.helperRecurrent && (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT)) {
                View.VISIBLE
            } else {
                View.GONE
            },
        )
        when (row.button) {
            RowButton.NONE -> {
                v.setViewVisibility(R.id.row_btn, View.INVISIBLE)
                v.setViewVisibility(R.id.row_btn_icon, View.GONE)
                v.setViewVisibility(R.id.row_btn_text, View.GONE)
            }
            RowButton.LINK -> {
                v.setViewVisibility(R.id.row_btn, View.VISIBLE)
                v.setInt(R.id.row_btn, "setBackgroundResource", R.drawable.btn_plus)
                v.setViewVisibility(R.id.row_btn_icon, View.GONE)
                v.setViewVisibility(R.id.row_btn_text, View.VISIBLE)
                v.setTextViewText(R.id.row_btn_text, "+")
                v.setTextColor(R.id.row_btn_text, COLOR_WHITE)
                v.setTextViewTextSize(R.id.row_btn_text, android.util.TypedValue.COMPLEX_UNIT_DIP, if (compact) 13f else 15f)
            }
            RowButton.APPRENTICE, RowButton.LAB_ASSISTANT -> {
                v.setViewVisibility(R.id.row_btn, View.VISIBLE)
                v.setInt(R.id.row_btn, "setBackgroundResource", R.drawable.btn_helper)
                val name = if (row.button == RowButton.APPRENTICE) "apprentice" else "lab_assistant"
                val badge = icons.bitmap(name, ((if (compact) 19 else 22) * density).roundToInt())
                if (badge != null) {
                    v.setImageViewBitmap(R.id.row_btn_icon, badge)
                    v.setViewVisibility(R.id.row_btn_icon, View.VISIBLE)
                    v.setViewVisibility(R.id.row_btn_text, View.GONE)
                } else {
                    v.setViewVisibility(R.id.row_btn_icon, View.GONE)
                    v.setViewVisibility(R.id.row_btn_text, View.VISIBLE)
                    v.setTextViewText(R.id.row_btn_text, "H")
                    v.setTextColor(R.id.row_btn_text, COLOR_SYNC_TEXT)
                    v.setTextViewTextSize(R.id.row_btn_text, android.util.TypedValue.COMPLEX_UNIT_DIP, 10f)
                }
            }
        }
        return v
    }

    @DrawableRes
    private fun fallbackDrawable(icon: FallbackIcon): Int = when (icon) {
        FallbackIcon.BUILDING -> R.drawable.ic_cat_building
        FallbackIcon.TROOP -> R.drawable.ic_cat_troop
        FallbackIcon.SQUAD -> R.drawable.ic_cat_squad
        FallbackIcon.SPELL -> R.drawable.ic_cat_spell
        FallbackIcon.PET -> R.drawable.ic_cat_pet
    }

    private fun tapUri(action: String, arg: String, widgetId: Int, accountTag: String? = null): Uri =
        Uri.Builder().scheme("clashtimer").authority("tap").appendPath(action).appendPath(arg)
            .apply {
                if (widgetId != 0) appendQueryParameter("wid", widgetId.toString())
                if (!accountTag.isNullOrBlank()) appendQueryParameter("tag", accountTag)
            }
            .build()

    private fun tapFillInIntent(action: String, arg: String, widgetId: Int, accountTag: String? = null): Intent =
        Intent().setData(tapUri(action, arg, widgetId, accountTag))

    private fun tapTemplateIntent(widgetId: Int): PendingIntent {
        val intent = Intent(context, ClashWidgetReceiver::class.java).setAction(ClashWidgetReceiver.ACTION_TAP)
        val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context, TapCodes.requestCode("list", "template", widgetId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutability,
        )
    }

    /**
     * Broadcast to [ClashWidgetReceiver] for a button tap, handled in the background (no activity, no popup).
     * Every button gets its own PendingIntent: a distinct URI (widget + action + argument) and a distinct request
     * code, so no two buttons or rows can ever share or overwrite each other's intent.
     */
    private fun tapIntent(action: String, arg: String, widgetId: Int = 0, accountTag: String? = null): PendingIntent {
        val uri = tapUri(action, arg, widgetId, accountTag)
        val intent = Intent(context, ClashWidgetReceiver::class.java)
            .setAction(ClashWidgetReceiver.ACTION_TAP)
            .setData(uri)
        return PendingIntent.getBroadcast(
            context, TapCodes.requestCode(action, arg, widgetId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Player name + small gold `TH18` + optional dropdown `▾` chevron when multiple accounts are switchable. */
    private fun title(model: WidgetModel, showDropdownChevron: Boolean = false): CharSequence {
        val sb = SpannableStringBuilder(model.playerName)
        val badge = when {
            model.townHall != null -> " TH${model.townHall}"
            model.builderHall != null -> " BH${model.builderHall}"
            else -> null
        }
        badge?.let { text ->
            val start = sb.length
            sb.append(text)
            sb.setSpan(AbsoluteSizeSpan(12, true), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(COLOR_GOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (showDropdownChevron) {
            val start = sb.length
            sb.append(" ▾")
            sb.setSpan(AbsoluteSizeSpan(13, true), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(COLOR_GOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun syncIntent(): PendingIntent {
        val intent = SyncActivity.intent(context, SyncActivity.SOURCE_WIDGET)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAccountPickerIntent(widgetId: Int): PendingIntent {
        val intent = WidgetAccountPickerActivity.intent(context, widgetId)
        return PendingIntent.getActivity(
            context,
            TapCodes.requestCode("pick", "account", widgetId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(widgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            TapCodes.requestCode("open", "app", widgetId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val COLOR_GOLD = 0xFFFFD24A.toInt()
        private const val COLOR_SYNC_TEXT = 0xFF5A3500.toInt()

        private val CLOCK_TODAY: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        private val CLOCK_OTHER_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

        fun formatUpdateClock(epochSec: Long): String {
            val zone = ZoneId.systemDefault()
            val zdt = Instant.ofEpochSecond(epochSec).atZone(zone)
            val today = LocalDate.now(zone)
            return if (zdt.toLocalDate() == today) CLOCK_TODAY.format(zdt) else CLOCK_OTHER_DAY.format(zdt)
        }

        fun formatUpdateLabel(epochSec: Long, @Suppress("UNUSED_PARAMETER") multi: Boolean, strings: CoreStrings): String =
            strings.updatedAtLabel(formatUpdateClock(epochSec))
    }
}

/**
 * Icons from `assets/icons/` (64×64 WebP made by tools/gen_icons.cjs; see tools/icon_checklist.txt),
 * scaled to their on-screen size and cached. A hand-added `<name>.png` works too.
 */
class WidgetIcons private constructor(private val context: Context) {

    /** File names present in `assets/icons/`. */
    val available: Set<String> by lazy {
        runCatching { context.assets.list("icons")?.toSet() }.getOrNull() ?: emptySet()
    }

    private val cache = LruCache<String, Bitmap>(64)

    /** Icons the player picked on the "Unknown items" screen: `files/user_icons/<id>.webp`. */
    private val userDir: File get() = File(context.filesDir, USER_DIR)

    fun hasBundled(name: String): Boolean = EXTENSIONS.any { "$name.$it" in available }

    fun userIcon(name: String): File? = File(userDir, "$name.webp").takeIf { it.isFile }

    /**
     * The player's icon for [name] if there is one (it beats the bundled one), else
     * `assets/icons/<name>.webp` (or `.png`), scaled to [sizePx]; null if there is neither.
     */
    fun bitmap(name: String, sizePx: Int): Bitmap? {
        val user = userIcon(name)
        val file = if (user != null) null else EXTENSIONS.map { "$name.$it" }.firstOrNull { it in available }
        if (user == null && file == null) return null
        val key = "${user?.path ?: file}@$sizePx"
        cache.get(key)?.let { return it }
        val decoded = runCatching {
            if (user != null) BitmapFactory.decodeFile(user.path)
            else context.assets.open("icons/$file").use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        val scaled = if (decoded.width == sizePx && decoded.height == sizePx) decoded else {
            val scale = sizePx.toFloat() / maxOf(decoded.width, decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).roundToInt().coerceAtLeast(1),
                (decoded.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
        }
        cache.put(key, scaled)
        return scaled
    }

    /**
     * Saves [source] as the player's icon for [id]: centre-cropped to a square, scaled to 64×64 and
     * stored as WebP in app storage (no storage permission, nothing leaves the phone).
     */
    fun saveUserIcon(id: Int, source: Bitmap): Boolean {
        val side = minOf(source.width, source.height)
        if (side <= 0) return false
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val icon = Bitmap.createScaledBitmap(square, USER_ICON_PX, USER_ICON_PX, true)
        userDir.mkdirs()
        val tmp = File(userDir, "$id.webp.tmp")
        val ok = runCatching {
            tmp.outputStream().use { out ->
                @Suppress("DEPRECATION")
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSLESS
                else Bitmap.CompressFormat.WEBP
                icon.compress(format, 100, out)
            }
        }.getOrDefault(false) && tmp.renameTo(File(userDir, "$id.webp"))
        if (!ok) tmp.delete()
        cache.evictAll()
        return ok
    }

    fun deleteUserIcon(id: Int) {
        File(userDir, "$id.webp").delete()
        cache.evictAll()
    }

    companion object {
        private val EXTENSIONS = listOf("webp", "png")
        private const val USER_DIR = "user_icons"
        const val USER_ICON_PX = 64

        @Volatile private var instance: WidgetIcons? = null

        fun get(context: Context): WidgetIcons = instance ?: synchronized(this) {
            instance ?: WidgetIcons(context.applicationContext).also { instance = it }
        }
    }
}
