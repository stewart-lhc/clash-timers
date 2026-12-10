package com.kuswa.clashtimer.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal object ShareCardPrimitives {

    fun isLatinDisplaySafe(text: String): Boolean {
        for (ch in text) {
            if (ch.code > 0x024F && ch != '·' && ch != '•' && ch != '×') {
                return false
            }
        }
        return true
    }

    fun resolveDisplayTypeface(text: String, displayTf: Typeface): Typeface =
        if (isLatinDisplaySafe(text)) displayTf else Typeface.DEFAULT_BOLD

    fun makePaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        typeface: Typeface? = null,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        this.typeface = typeface ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun ellipsize(
        text: String,
        maxWidth: Float,
        size: Float,
        bold: Boolean = false,
        typeface: Typeface? = null,
    ): String {
        val p = makePaint(size, Color.WHITE, bold, typeface)
        return TextUtils.ellipsize(text, p, maxWidth.coerceAtLeast(36f), TextUtils.TruncateAt.END).toString()
    }

    // -------------------------------------------------------------------------
    // Supercell-style chunky outlined game text & crisp parchment ink text
    // -------------------------------------------------------------------------
    fun drawClashText(
        c: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        fillTop: Int = Color.WHITE,
        fillBottom: Int = fillTop,
        displayTf: Typeface,
        align: Paint.Align = Paint.Align.LEFT,
        strokeWidth: Float = (size * 0.14f).coerceIn(3f, 8.5f),
        shadowOffsetY: Float = (size * 0.08f).coerceIn(2.5f, 6f),
    ) {
        if (text.isEmpty()) return
        val tf = resolveDisplayTypeface(text, displayTf)

        val shadowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = tf
            textAlign = align
            style = Paint.Style.FILL_AND_STROKE
            this.strokeWidth = strokeWidth
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = ShareCardTheme.TEXT_SHADOW_DARK
        }
        c.drawText(text, x, y + shadowOffsetY, shadowPaint)

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = tf
            textAlign = align
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = ShareCardTheme.TEXT_STROKE_DARK
        }
        c.drawText(text, x, y, strokePaint)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = tf
            textAlign = align
            style = Paint.Style.FILL
            if (fillTop != fillBottom) {
                shader = LinearGradient(0f, y - size * 0.85f, 0f, y + size * 0.15f, fillTop, fillBottom, Shader.TileMode.CLAMP)
            } else {
                color = fillTop
            }
        }
        c.drawText(text, x, y, fillPaint)
    }

    fun drawClashTextCenter(
        c: Canvas,
        text: String,
        centerX: Float,
        y: Float,
        size: Float,
        fillTop: Int = Color.WHITE,
        fillBottom: Int = fillTop,
        displayTf: Typeface,
        strokeWidth: Float = (size * 0.14f).coerceIn(3f, 8.5f),
    ) = drawClashText(c, text, centerX, y, size, fillTop, fillBottom, displayTf, Paint.Align.CENTER, strokeWidth)

    fun drawClashTextRight(
        c: Canvas,
        text: String,
        rightX: Float,
        y: Float,
        size: Float,
        fillTop: Int = Color.WHITE,
        fillBottom: Int = fillTop,
        displayTf: Typeface,
        strokeWidth: Float = (size * 0.14f).coerceIn(3f, 8.5f),
    ) = drawClashText(c, text, rightX, y, size, fillTop, fillBottom, displayTf, Paint.Align.RIGHT, strokeWidth)

    fun drawInkText(
        c: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        typeface: Typeface? = null,
    ) {
        c.drawText(text, x, y, makePaint(size, color, bold, typeface))
    }

    fun drawInkTextRight(
        c: Canvas,
        text: String,
        rightX: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        typeface: Typeface? = null,
    ) {
        val p = makePaint(size, color, bold, typeface).apply { textAlign = Paint.Align.RIGHT }
        c.drawText(text, rightX, y, p)
    }

    fun drawInkTextCenter(
        c: Canvas,
        text: String,
        centerX: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        typeface: Typeface? = null,
    ) {
        val p = makePaint(size, color, bold, typeface).apply { textAlign = Paint.Align.CENTER }
        c.drawText(text, centerX, y, p)
    }

    // -------------------------------------------------------------------------
    // Outer Carved Oak & Double-Beveled Gold Poster Board + 4 Corner Ornaments
    // -------------------------------------------------------------------------
    fun drawClashPosterBoard(
        c: Canvas,
        totalH: Int,
        ambientAccent: Int,
        cornerGoldBmp: Bitmap?,
        boardTop: Int = ShareCardTheme.BOARD_TOP,
        boardMid: Int = ShareCardTheme.BOARD_MID,
        boardBottom: Int = ShareCardTheme.BOARD_BOTTOM,
    ) {
        val w = ShareCardTheme.POSTER_WIDTH.toFloat()
        val h = totalH.toFloat()

        // Base carved wood/stone gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(boardTop, boardMid, boardBottom),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle diagonal tactical weave micro-texture
        val weavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x0AFFE39E
            strokeWidth = 1.5f
        }
        var sx = -h
        while (sx < w + h) {
            c.drawLine(sx, 0f, sx + h * 0.45f, h, weavePaint)
            sx += 44f
        }

        // Subtle radial ambient glow matching card theme
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, 220f, 640f,
                intArrayOf((ambientAccent and 0x00FFFFFF) or 0x2A000000, 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w, 860f.coerceAtMost(h), glowPaint)

        // Double-beveled outer metallic gold frame
        val outerRect = RectF(14f, 14f, w - 14f, h - 14f)
        val innerRect = RectF(22f, 22f, w - 22f, h - 22f)

        val darkFrameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = ShareCardTheme.FRAME_INNER_SEAM
        }
        c.drawRoundRect(outerRect, 28f, 28f, darkFrameStroke)

        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            shader = LinearGradient(
                0f, 14f, w, h - 14f,
                intArrayOf(
                    ShareCardTheme.FRAME_GOLD_BRIGHT,
                    ShareCardTheme.FRAME_GOLD_MID,
                    ShareCardTheme.FRAME_GOLD_DARK,
                    ShareCardTheme.FRAME_GOLD_MID,
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRoundRect(outerRect, 28f, 28f, goldStroke)

        val innerSeam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x55FFE37E
        }
        c.drawRoundRect(innerRect, 22f, 22f, innerSeam)

        // 4 Mirrored Gold Filigree Corner Brackets
        if (cornerGoldBmp != null) {
            val cSize = 86f
            val inset = 10f
            val bmPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val src = Rect(0, 0, cornerGoldBmp.width, cornerGoldBmp.height)

            // Top-Left
            c.drawBitmap(cornerGoldBmp, src, RectF(inset, inset, inset + cSize, inset + cSize), bmPaint)

            // Top-Right
            c.save()
            c.translate(w - inset, inset)
            c.scale(-1f, 1f)
            c.drawBitmap(cornerGoldBmp, src, RectF(0f, 0f, cSize, cSize), bmPaint)
            c.restore()

            // Bottom-Left
            c.save()
            c.translate(inset, h - inset)
            c.scale(1f, -1f)
            c.drawBitmap(cornerGoldBmp, src, RectF(0f, 0f, cSize, cSize), bmPaint)
            c.restore()

            // Bottom-Right
            c.save()
            c.translate(w - inset, h - inset)
            c.scale(-1f, -1f)
            c.drawBitmap(cornerGoldBmp, src, RectF(0f, 0f, cSize, cSize), bmPaint)
            c.restore()
        }
    }

    // -------------------------------------------------------------------------
    // Hero Stage Backdrop (Full-bleed rounded top art + smooth bottom fade)
    // -------------------------------------------------------------------------
    fun drawHeroStageBackdrop(
        c: Canvas,
        backdropBmp: Bitmap?,
        stageHeight: Float,
        fadeToColor: Int = ShareCardTheme.BOARD_TOP,
    ) {
        if (backdropBmp == null) return
        val inset = 22f
        val dst = RectF(inset, inset, ShareCardTheme.POSTER_WIDTH - inset, inset + stageHeight)
        val save = c.save()
        val path = Path().apply {
            addRoundRect(dst, floatArrayOf(22f, 22f, 22f, 22f, 0f, 0f, 0f, 0f), Path.Direction.CW)
        }
        c.clipPath(path)

        val bw = backdropBmp.width.toFloat().coerceAtLeast(1f)
        val bh = backdropBmp.height.toFloat().coerceAtLeast(1f)
        val scale = maxOf(dst.width() / bw, dst.height() / bh)
        val rw = bw * scale
        val rh = bh * scale
        val target = RectF(
            dst.centerX() - rw / 2f,
            dst.top,
            dst.centerX() + rw / 2f,
            dst.top + rh,
        )
        c.drawBitmap(
            backdropBmp,
            Rect(0, 0, backdropBmp.width, backdropBmp.height),
            target,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )

        // Top subtle dark vignette for ribbon legibility
        val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, dst.top, 0f, dst.top + 110f,
                0x880B0806.toInt(), 0x000B0806,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(dst.left, dst.top, dst.right, dst.top + 110f, topScrim)

        // Multi-stop bottom fade into board color
        val bottomFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, dst.bottom - stageHeight * 0.45f, 0f, dst.bottom,
                intArrayOf(0x00000000, (fadeToColor and 0x00FFFFFF) or 0xAA000000.toInt(), fadeToColor),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(dst.left, dst.bottom - stageHeight * 0.45f, dst.right, dst.bottom, bottomFade)
        c.restoreToCount(save)
    }

    // -------------------------------------------------------------------------
    // 3D Sculpted Clash Banner Ribbon (Section & Poster Header)
    // -------------------------------------------------------------------------
    fun drawClashRibbon(
        c: Canvas,
        centerX: Float,
        topY: Float,
        width: Float,
        height: Float,
        tone: RibbonTone,
        title: String,
        displayTf: Typeface,
        titleSize: Float = 27f,
        leadingIcon: Bitmap? = null,
        notchedEnds: Boolean = true,
    ) {
        val left = centerX - width / 2f
        val right = centerX + width / 2f
        val bottom = topY + height
        val notch = if (notchedEnds) height * 0.30f else 0f

        fun ribbonPath(dy: Float = 0f, inset: Float = 0f): Path = Path().apply {
            val l = left + inset
            val r = right - inset
            val t = topY + dy + inset
            val b = bottom + dy - inset
            val midY = (t + b) / 2f
            if (notchedEnds) {
                moveTo(l, t)
                lineTo(r, t)
                lineTo(r - notch, midY)
                lineTo(r, b)
                lineTo(l, b)
                lineTo(l + notch, midY)
                close()
            } else {
                addRoundRect(RectF(l, t, r, b), 16f, 16f, Path.Direction.CW)
            }
        }

        // Drop shadow
        c.drawPath(
            ribbonPath(dy = 5f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x990A0503.toInt() },
        )

        // Dark 3D bottom lip
        c.drawPath(
            ribbonPath(dy = 4f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone.lipDark },
        )

        // Main glossy gradient body
        val mainPath = ribbonPath()
        c.drawPath(
            mainPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, topY, 0f, bottom,
                    intArrayOf(tone.top, tone.mid, tone.bottom),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Upper specular highlight band clipped inside ribbon
        val save = c.save()
        c.clipPath(mainPath)
        c.drawRect(
            left, topY, right, topY + height * 0.44f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38FFFFFF },
        )
        c.restoreToCount(save)

        // Crisp dark outline
        c.drawPath(
            mainPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.8f
                color = tone.outline
                strokeJoin = Paint.Join.ROUND
            },
        )

        // Optional leading icon + centered Supercell outlined title
        val safeMaxTextW = width - notch * 2.2f - (if (leadingIcon != null) height * 0.9f else 28f)
        val clippedTitle = ellipsize(title, safeMaxTextW, titleSize, bold = true, typeface = resolveDisplayTypeface(title, displayTf))
        val textW = makePaint(titleSize, Color.WHITE, bold = true, typeface = resolveDisplayTypeface(clippedTitle, displayTf)).measureText(clippedTitle)
        val iconSize = if (leadingIcon != null) height * 0.64f else 0f
        val iconGap = if (leadingIcon != null) 10f else 0f
        val totalContentW = textW + iconSize + iconGap
        val startX = centerX - totalContentW / 2f

        if (leadingIcon != null) {
            val iy = topY + (height - iconSize) / 2f
            drawBitmapInRect(c, leadingIcon, RectF(startX, iy, startX + iconSize, iy + iconSize))
        }
        val textX = startX + iconSize + iconGap + textW / 2f
        val baseline = topY + height * 0.66f
        drawClashTextCenter(c, clippedTitle, textX, baseline, titleSize, tone.textColor, tone.textColor, displayTf)
    }

    // -------------------------------------------------------------------------
    // 3D Glossy Supercell Gem Pill Button
    // -------------------------------------------------------------------------
    fun measureGemPillWidth(text: String, textSize: Float = 23f, displayTf: Typeface? = null): Float {
        val tf = if (displayTf != null) resolveDisplayTypeface(text, displayTf) else Typeface.DEFAULT_BOLD
        val p = makePaint(textSize, Color.WHITE, bold = true, typeface = tf)
        return p.measureText(text) + 38f
    }

    fun drawClashGemPill(
        c: Canvas,
        text: String,
        x: Float,
        y: Float,
        tone: RibbonTone,
        displayTf: Typeface,
        textSize: Float = 23f,
        height: Float = 44f,
        minWidth: Float = 0f,
    ): Float {
        val tf = resolveDisplayTypeface(text, displayTf)
        val meas = makePaint(textSize, Color.WHITE, bold = true, typeface = tf).measureText(text)
        val w = (meas + 38f).coerceAtLeast(minWidth)
        val r = height * 0.34f

        // 3D darker bottom lip
        c.drawRoundRect(
            RectF(x, y + 3f, x + w, y + height + 3f),
            r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone.lipDark },
        )
        // Main body
        val rect = RectF(x, y, x + w, y + height)
        c.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, y, 0f, y + height, tone.top, tone.bottom, Shader.TileMode.CLAMP)
            },
        )
        // Upper gloss reflection
        val save = c.save()
        c.clipPath(Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) })
        c.drawRoundRect(
            RectF(x + 2f, y + 2f, x + w - 2f, y + height * 0.46f),
            r * 0.7f, r * 0.7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x45FFFFFF },
        )
        c.restoreToCount(save)

        // Crisp dark outline
        c.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                color = tone.outline
            },
        )

        val baseline = y + height * 0.69f
        drawClashTextCenter(c, text, x + w / 2f, baseline, textSize, tone.textColor, tone.textColor, displayTf, strokeWidth = 3.2f)
        return w
    }

    /** Draws an 8-scalloped Clash-style emerald rosette with a gold rim and bold white checkmark. */
    fun drawVerifiedSeal(c: Canvas, cx: Float, cy: Float, radius: Float) {
        val valleyR = radius * 0.79f
        val ctrlR = radius * 1.07f
        val path = Path()
        val steps = 8
        for (i in 0 until steps) {
            val startDeg = -22.5 + i * 45.0
            val ctrlDeg = i * 45.0
            val endDeg = 22.5 + i * 45.0
            val sx = (cx + cos(Math.toRadians(startDeg)) * valleyR).toFloat()
            val sy = (cy + sin(Math.toRadians(startDeg)) * valleyR).toFloat()
            val kx = (cx + cos(Math.toRadians(ctrlDeg)) * ctrlR).toFloat()
            val ky = (cy + sin(Math.toRadians(ctrlDeg)) * ctrlR).toFloat()
            val ex = (cx + cos(Math.toRadians(endDeg)) * valleyR).toFloat()
            val ey = (cy + sin(Math.toRadians(endDeg)) * valleyR).toFloat()
            if (i == 0) path.moveTo(sx, sy)
            path.quadTo(kx, ky, ex, ey)
        }
        path.close()

        c.save()
        c.translate(0f, 1.5f)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x7709220F })
        c.restore()

        c.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, cy - radius, 0f, cy + radius,
                    0xFF52E373.toInt(), 0xFF1F963F.toInt(), Shader.TileMode.CLAMP,
                )
            },
        )
        c.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (radius * 0.14f).coerceAtLeast(1.6f)
                strokeJoin = Paint.Join.ROUND
                color = 0xFFF5C94C.toInt()
            },
        )
        c.drawCircle(cx, cy, radius * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })

        val checkPath = Path().apply {
            moveTo(cx - radius * 0.36f, cy + radius * 0.03f)
            lineTo(cx - radius * 0.10f, cy + radius * 0.30f)
            lineTo(cx + radius * 0.39f, cy - radius * 0.27f)
        }
        c.drawPath(
            checkPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (radius * 0.24f).coerceAtLeast(2.2f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = Color.WHITE
            },
        )
    }

    private fun verifiedBadgeLabel(zh: Boolean): String = if (zh) "官方认证" else "Verified"

    fun measureVerifiedNameBadgeWidth(
        zh: Boolean,
        displayTf: Typeface,
        height: Float = 42f,
    ): Float {
        val text = verifiedBadgeLabel(zh)
        val textSize = height * 0.50f
        val tf = resolveDisplayTypeface(text, displayTf)
        val textW = makePaint(textSize, Color.WHITE, bold = true, typeface = tf).measureText(text)
        val sealR = height * 0.30f
        val padL = height * 0.24f
        val sealGap = height * 0.15f
        val padR = height * 0.28f
        return padL + sealR * 2f + sealGap + textW + padR
    }

    fun drawVerifiedNameBadge(
        c: Canvas,
        x: Float,
        y: Float,
        zh: Boolean,
        displayTf: Typeface,
        height: Float = 42f,
    ): Float {
        val text = verifiedBadgeLabel(zh)
        val textSize = height * 0.50f
        val sealR = height * 0.30f
        val padL = height * 0.24f
        val sealGap = height * 0.15f
        val w = measureVerifiedNameBadgeWidth(zh, displayTf, height)
        val r = height * 0.42f

        c.drawRoundRect(
            RectF(x, y + 3f, x + w, y + height + 3f),
            r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E4A1E.toInt() },
        )

        val rect = RectF(x, y, x + w, y + height)
        c.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, y, 0f, y + height,
                    0xFF4CD964.toInt(), 0xFF1D8C3B.toInt(), Shader.TileMode.CLAMP,
                )
            },
        )

        val save = c.save()
        c.clipPath(Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) })
        c.drawRoundRect(
            RectF(x + 2f, y + 2f, x + w - 2f, y + height * 0.46f),
            r * 0.7f, r * 0.7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3DFFFFFF },
        )
        c.restoreToCount(save)

        c.drawRoundRect(
            rect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                color = 0xFFF5C94C.toInt()
            },
        )

        val sealCx = x + padL + sealR
        val sealCy = y + height / 2f
        drawVerifiedSeal(c, sealCx, sealCy, sealR)

        val textX = sealCx + sealR + sealGap
        val baseline = y + height * 0.68f
        drawClashText(c, text, textX, baseline, textSize, Color.WHITE, 0xFFE6FFE8.toInt(), displayTf, strokeWidth = 3.0f)
        return w
    }

    // -------------------------------------------------------------------------
    // Carved Wood & Parchment Plaques + Ivory / Sunlit-Gold Item Slots
    // -------------------------------------------------------------------------
    fun drawParchmentPlaque(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float = 22f,
    ) {
        val rect = RectF(left, top, right, bottom)
        // Drop shadow
        c.drawRoundRect(
            RectF(left, top + 6f, right, bottom + 6f),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x800B0603.toInt() },
        )
        // Dark bronze/wood outer bezel
        c.drawRoundRect(
            RectF(left - 3f, top - 3f, right + 3f, bottom + 3f),
            radius + 2f, radius + 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.PARCHMENT_BEZEL_WOOD },
        )
        // Parchment cream fill
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, top, 0f, bottom,
                    ShareCardTheme.PARCHMENT_TOP, ShareCardTheme.PARCHMENT_BOTTOM,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        // Inner warm bevel border
        c.drawRoundRect(
            RectF(left + 1.5f, top + 1.5f, right - 1.5f, bottom - 1.5f),
            radius - 1f, radius - 1f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = ShareCardTheme.PARCHMENT_BEVEL_LIGHT
            },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                color = ShareCardTheme.PARCHMENT_BEZEL_SHADOW
            },
        )
    }

    fun drawParchmentSlot(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float = 14f,
        fillColor: Int = ShareCardTheme.SLOT_IVORY,
        borderColor: Int = ShareCardTheme.SLOT_IVORY_BORDER,
    ) {
        val rect = RectF(left, top, right, bottom)
        // Subtle 2px bottom rim
        c.drawRoundRect(
            RectF(left, top + 2f, right, bottom + 2f),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.SLOT_IVORY_BOTTOM_RIM },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = borderColor
            },
        )
    }

    fun drawHighlightedGoldSlot(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float = 14f,
    ) {
        val rect = RectF(left, top, right, bottom)
        c.drawRoundRect(
            RectF(left, top + 2.5f, right, bottom + 2.5f),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD08C1C.toInt() },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, top, 0f, bottom,
                    ShareCardTheme.SLOT_GOLD_TOP, ShareCardTheme.SLOT_GOLD_BOTTOM,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = ShareCardTheme.SLOT_GOLD_BORDER
            },
        )
    }

    fun drawDarkSculptedPanel(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        topColor: Int,
        bottomColor: Int,
        borderColor: Int,
        radius: Float = 18f,
        strokeWidth: Float = 2.5f,
    ) {
        val rect = RectF(left, top, right, bottom)
        c.drawRoundRect(
            RectF(left, top + 4f, right, bottom + 4f),
            radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88080402.toInt() },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, top, 0f, bottom, topColor, bottomColor, Shader.TileMode.CLAMP)
            },
        )
        // Subtle top inner sheen
        c.drawRoundRect(
            RectF(left + 2f, top + 2f, right - 2f, bottom - 2f),
            radius - 2f, radius - 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = 1.2f
                color = 0x33FFFFFF
            },
        )
        c.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = borderColor
            },
        )
    }

    // -------------------------------------------------------------------------
    // Ornate Metallic Crest Frame (Badges, TH Icons, Hero Icons)
    // -------------------------------------------------------------------------
    fun drawClashCrest(
        c: Canvas,
        bmp: Bitmap?,
        x: Float,
        y: Float,
        size: Float,
        ringColorTop: Int = ShareCardTheme.FRAME_GOLD_BRIGHT,
        ringColorBottom: Int = ShareCardTheme.FRAME_GOLD_DARK,
        innerBgTop: Int = 0xFF2B211B.toInt(),
        innerBgBottom: Int = 0xFF16100C.toInt(),
        cornerRadius: Float = size * 0.24f,
    ) {
        val outer = RectF(x, y, x + size, y + size)
        // Drop shadow
        c.drawRoundRect(
            RectF(x, y + 4f, x + size, y + size + 4f),
            cornerRadius, cornerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x990A0503.toInt() },
        )
        // Dark outer outline
        c.drawRoundRect(
            RectF(x - 2f, y - 2f, x + size + 2f, y + size + 2f),
            cornerRadius + 2f, cornerRadius + 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.TEXT_STROKE_DARK },
        )
        // Metallic beveled ring
        c.drawRoundRect(
            outer, cornerRadius, cornerRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, y, 0f, y + size, ringColorTop, ringColorBottom, Shader.TileMode.CLAMP)
            },
        )
        // Recessed inner pit
        val rim = (size * 0.065f).coerceAtLeast(3.5f)
        val inner = RectF(x + rim, y + rim, x + size - rim, y + size - rim)
        val innerR = (cornerRadius - rim * 0.6f).coerceAtLeast(6f)
        c.drawRoundRect(
            inner, innerR, innerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, inner.top, 0f, inner.bottom, innerBgTop, innerBgBottom, Shader.TileMode.CLAMP)
            },
        )
        c.drawRoundRect(
            inner, innerR, innerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = 0x80090503.toInt()
            },
        )

        if (bmp != null) {
            val pad = size * 0.13f
            drawBitmapInRect(c, bmp, RectF(x + pad, y + pad, x + size - pad, y + size - pad))
        }
    }

    // -------------------------------------------------------------------------
    // 3D Glossy COC Progress Bar
    // -------------------------------------------------------------------------
    fun drawClashProgressBar(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        progress: Float,
        tone: RibbonTone,
    ) {
        val r = h / 2f
        val track = RectF(x, y, x + w, y + h)
        c.drawRoundRect(track, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.DARK_OAK_TRACK })
        c.drawRoundRect(
            track, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = ShareCardTheme.DARK_OAK_BORDER
            },
        )

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val fillW = (w * clamped).coerceAtLeast(h)
            val fillRect = RectF(x + 1.5f, y + 1.5f, x + fillW - 1.5f, y + h - 1.5f)
            val fr = (r - 1.5f).coerceAtLeast(2f)
            c.drawRoundRect(
                fillRect, fr, fr,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, fillRect.top, 0f, fillRect.bottom, tone.top, tone.bottom, Shader.TileMode.CLAMP)
                },
            )
            // Specular top strip
            val save = c.save()
            c.clipPath(Path().apply { addRoundRect(fillRect, fr, fr, Path.Direction.CW) })
            c.drawRect(
                fillRect.left, fillRect.top, fillRect.right, fillRect.top + fillRect.height() * 0.42f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF },
            )
            c.restoreToCount(save)
        }
    }

    // -------------------------------------------------------------------------
    // 3D War Stars (Real Supercell-derived 3D gold/empty star bitmaps)
    // -------------------------------------------------------------------------
    fun drawWarStars(
        c: Canvas,
        starsEarned: Int,
        startX: Float,
        centerY: Float,
        starSize: Float,
        gap: Float,
        goldStarBmp: Bitmap?,
        emptyStarBmp: Bitmap?,
    ) {
        val count = starsEarned.coerceIn(0, 3)
        for (i in 0 until 3) {
            val sx = startX + i * (starSize + gap)
            val sy = centerY - starSize / 2f
            val bmp = if (i < count) goldStarBmp else emptyStarBmp
            if (bmp != null) {
                drawBitmapInRect(c, bmp, RectF(sx, sy, sx + starSize, sy + starSize))
            } else {
                drawFallbackVectorStar(c, sx + starSize / 2f, centerY, starSize * 0.46f, filled = i < count)
            }
        }
    }

    private fun drawFallbackVectorStar(c: Canvas, cx: Float, cy: Float, outerR: Float, filled: Boolean) {
        val innerR = outerR * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val ang = Math.toRadians((i * 36 - 90).toDouble())
            val r = if (i % 2 == 0) outerR else innerR
            val px = (cx + cos(ang) * r).toFloat()
            val py = (cy + sin(ang) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (filled) ShareCardTheme.GOLD_MID else 0xFF473E37.toInt()
            },
        )
        c.drawPath(
            path,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = ShareCardTheme.TEXT_STROKE_DARK
            },
        )
    }

    // -------------------------------------------------------------------------
    // Bitmap Helpers
    // -------------------------------------------------------------------------
    fun drawBitmapInRect(c: Canvas, bmp: Bitmap, dst: RectF) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(dst.width() / bw, dst.height() / bh)
        val rw = bw * scale
        val rh = bh * scale
        val cx = dst.centerX()
        val cy = dst.centerY()
        val target = RectF(cx - rw / 2f, cy - rh / 2f, cx + rw / 2f, cy + rh / 2f)
        c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), target, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    fun drawBitmapCenterCropRounded(c: Canvas, bmp: Bitmap, dst: RectF, radius: Float) {
        val save = c.save()
        c.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) })
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = maxOf(dst.width() / bw, dst.height() / bh)
        val rw = bw * scale
        val rh = bh * scale
        val target = RectF(
            dst.centerX() - rw / 2f,
            dst.centerY() - rh / 2f,
            dst.centerX() + rw / 2f,
            dst.centerY() + rh / 2f,
        )
        c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), target, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        c.restoreToCount(save)
    }

    // -------------------------------------------------------------------------
    // CCBuddy Branded Gold-Engraved Footer + GitHub Star/APK QR Referral Card
    // -------------------------------------------------------------------------
    fun drawClashFooter(
        c: Canvas,
        totalH: Int,
        dateText: String,
        zh: Boolean,
        villagerBmp: Bitmap?,
        qrBmp: Bitmap? = null,
        displayTf: Typeface = Typeface.DEFAULT_BOLD,
    ) {
        val pad = ShareCardTheme.OUTER_PAD
        val w = ShareCardTheme.POSTER_WIDTH.toFloat()
        val divY = totalH - 364f

        // Engraved gold gradient divider with center diamond ornament
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.4f
            shader = LinearGradient(
                pad, divY, w - pad, divY,
                intArrayOf(0x00D69824, 0x99FFE37E.toInt(), 0x00D69824),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawLine(pad, divY, w / 2f - 18f, divY, linePaint)
        c.drawLine(w / 2f + 18f, divY, w - pad, divY, linePaint)

        val dPath = Path().apply {
            moveTo(w / 2f, divY - 8f)
            lineTo(w / 2f + 9f, divY)
            lineTo(w / 2f, divY + 8f)
            lineTo(w / 2f - 9f, divY)
            close()
        }
        c.drawPath(dPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.FRAME_GOLD_BRIGHT })

        // Sculpted dark walnut GitHub Referral Card (height = 282f)
        val panelTop = totalH - 346f
        val panelBottom = totalH - 64f
        drawDarkSculptedPanel(
            c = c,
            left = pad,
            top = panelTop,
            right = w - pad,
            bottom = panelBottom,
            topColor = 0xFF261C15.toInt(),
            bottomColor = 0xFF16100C.toInt(),
            borderColor = ShareCardTheme.FRAME_GOLD_MID,
            radius = 22f,
            strokeWidth = 2.6f,
        )

        // Right-side Exact 1:1 259x259 QR Code Plate (preserves full 4-module quiet zone)
        val qrTargetSize = 259
        val qrLeftInt = (w - pad - 14f - qrTargetSize).roundToInt()
        val qrTopInt = (panelTop + 11.5f).roundToInt()
        val qrPlateRect = RectF(
            qrLeftInt - 2f,
            qrTopInt - 2f,
            (qrLeftInt + qrTargetSize) + 2f,
            (qrTopInt + qrTargetSize) + 2f,
        )
        c.drawRoundRect(
            RectF(qrPlateRect.left, qrPlateRect.top + 3f, qrPlateRect.right, qrPlateRect.bottom + 3f),
            14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88080402.toInt() },
        )
        c.drawRoundRect(qrPlateRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        if (qrBmp != null) {
            val saveQr = c.save()
            c.clipPath(Path().apply { addRoundRect(qrPlateRect, 14f, 14f, Path.Direction.CW) })
            val dst = Rect(qrLeftInt, qrTopInt, qrLeftInt + qrTargetSize, qrTopInt + qrTargetSize)
            val paint = if (qrBmp.width == qrTargetSize && qrBmp.height == qrTargetSize) {
                Paint()
            } else {
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            }
            c.drawBitmap(qrBmp, Rect(0, 0, qrBmp.width, qrBmp.height), dst, paint)
            c.restoreToCount(saveQr)
        }
        c.drawRoundRect(
            qrPlateRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                color = ShareCardTheme.FRAME_GOLD_BRIGHT
            },
        )

        // Left-side Brand + GitHub Star & APK Download Callout
        val leftX = pad + 24f
        val maxTextW = qrLeftInt - leftX - 20f
        val brandCy = panelTop + 54f
        var titleX = leftX
        if (villagerBmp != null) {
            val badgeR = 28f
            val bx = leftX + badgeR
            c.drawCircle(bx, brandCy, badgeR + 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ShareCardTheme.FRAME_GOLD_MID })
            val save = c.save()
            c.clipPath(Path().apply { addCircle(bx, brandCy, badgeR, Path.Direction.CW) })
            c.drawCircle(bx, brandCy, badgeR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF116D82.toInt() })
            drawBitmapInRect(c, villagerBmp, RectF(bx - badgeR, brandCy - badgeR, bx + badgeR, brandCy + badgeR))
            c.restoreToCount(save)
            titleX = bx + badgeR + 16f
        }

        val brandTitle = if (zh) "CCBuddy · 部落冲突战备伴侣" else "CCBuddy · Clash Companion"
        drawInkText(
            c,
            ellipsize(brandTitle, qrLeftInt - titleX - 18f, 32f, bold = true),
            titleX,
            brandCy + 11f,
            32f,
            0xFFFFF3D4.toInt(),
            bold = true,
        )

        val headline = if (zh) "扫码访问 GitHub 主页" else "Scan to Visit GitHub"
        drawInkText(
            c,
            ellipsize(headline, maxTextW, 28f, bold = true),
            leftX,
            panelTop + 122f,
            28f,
            ShareCardTheme.FRAME_GOLD_BRIGHT,
            bold = true,
        )

        val subline = if (zh) {
            "点个 Star 支持开源 · 免费下载最新 APK"
        } else {
            "Star the repo & download the latest APK"
        }
        drawInkText(
            c,
            ellipsize(subline, maxTextW, 23f, bold = true),
            leftX,
            panelTop + 164f,
            23f,
            0xFFE8D8BC.toInt(),
            bold = true,
        )

        val pillTop = panelTop + 198f
        val pillH = 46f
        val starPill = if (zh) "★ 点亮 Star" else "★ Star Repo"
        val apkPill = if (zh) "↓ 免费下载 APK" else "↓ Get APK"
        var pillX = leftX
        pillX += drawClashGemPill(c, starPill, pillX, pillTop, RibbonTone.GOLD, displayTf, textSize = 22f, height = pillH) + 12f
        pillX += drawClashGemPill(c, apkPill, pillX, pillTop, RibbonTone.EMERALD, displayTf, textSize = 22f, height = pillH) + 14f

        val freeTag = if (zh) "开源无广告" else "Free · No Ads"
        val freeW = makePaint(22f, 0xFFB8A07E.toInt(), bold = true).measureText(freeTag)
        if (pillX + freeW <= qrLeftInt - 16f) {
            drawInkText(c, freeTag, pillX, panelTop + 229f, 22f, 0xFFB8A07E.toInt(), bold = true)
        }

        // Bottom Metadata Strip (inset 104f from outer edges, clear of 86x86 corner ornaments)
        val metaY = totalH - 28f
        drawInkText(c, ShareCardTheme.GITHUB_REPO_DISPLAY, 104f, metaY, 22f, 0xFFB8A07E.toInt(), bold = true)
        drawInkTextRight(c, dateText, w - 104f, metaY, 22f, 0xFFA6906F.toInt(), bold = true)
    }

    // -------------------------------------------------------------------------
    // Formatting Helpers
    // -------------------------------------------------------------------------
    fun formatDaysHours(sec: Long, zh: Boolean): String {
        if (sec <= 0L) return if (zh) "0天" else "0d"
        val hours = sec / 3600L
        val d = hours / 24L
        val h = hours % 24L
        return if (zh) {
            if (d > 0) "${d}d${h}h" else "${h}h"
        } else {
            if (d > 0) "${d}d ${h}h" else "${h}h"
        }
    }

    fun formatComma(value: Int): String = String.format(Locale.US, "%,d", value)

    fun formatPct(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }
}
