package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.LegendDayCardData
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.ShareCardType
import com.kuswa.clashtimer.core.VillageResumeCardData
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.share.ShareCardRenderer
import com.kuswa.clashtimer.share.ShareImageExporter
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SharePosterDialog(
    payload: ShareCardPayload,
    zh: Boolean,
    captionText: String? = null,
    copyLinkUrl: String? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()

    val supportsTagMask = payload is VillageResumeCardData || payload is LegendDayCardData
    var hideTag by remember(payload) {
        mutableStateOf(
            when (payload) {
                is VillageResumeCardData -> payload.hideTag
                is LegendDayCardData -> payload.hideTag
                else -> false
            },
        )
    }

    val effectivePayload = remember(payload, hideTag) {
        when (payload) {
            is VillageResumeCardData -> payload.copy(hideTag = hideTag)
            is LegendDayCardData -> payload.copy(hideTag = hideTag)
            else -> payload
        }
    }

    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var statusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    LaunchedEffect(effectivePayload, zh) {
        rendering = true
        val bmp = runCatching {
            ShareCardRenderer.render(context, effectivePayload, zh)
        }.getOrNull()
        renderedBitmap = bmp
        rendering = false
    }

    val savedMsg = stringResource(R.string.share_poster_saved)
    val saveFailedMsg = stringResource(R.string.share_poster_save_failed)
    val copiedMsg = stringResource(R.string.share_poster_copied)
    val chooserTitle = stringResource(R.string.share_poster_title)
    val filePrefix = when (effectivePayload.type) {
        ShareCardType.VILLAGE_RESUME -> "ccbuddy_resume"
        ShareCardType.WAR_REMINDER -> "ccbuddy_war"
        ShareCardType.CWL_SUMMARY -> "ccbuddy_cwl"
        ShareCardType.LEGEND_DAY -> "ccbuddy_legend"
        ShareCardType.LIBRARY_ITEM -> "ccbuddy_tactic"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasTop)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.slotBg)
                        .border(0.75.dp, palette.cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.btn_close),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.share_poster_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            ClashDivider()

            if (supportsTagMask) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.share_poster_hide_tag),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    ClashSwitch(checked = hideTag, onCheckedChange = { hideTag = it })
                }
            }

            if (statusMsg != null) {
                val (ok, msg) = statusMsg!!
                val tone = if (ok) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashCrimsonBright else ClashCrimson
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tone.copy(alpha = 0.14f))
                        .border(0.75.dp, tone.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_warning),
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = tone,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Poster preview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                val bmp = renderedBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.share_poster_title),
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.25.dp, ClashGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    )
                }
                if (rendering) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = ClashGold, modifier = Modifier.size(32.dp))
                            Text(
                                text = stringResource(R.string.share_poster_generating),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }

            ClashDivider()

            // Action bar
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (!copyLinkUrl.isNullOrBlank()) {
                    ClashButton(
                        onClick = {
                            ClashDeepLinkLauncher.copyToClipboard(context, "CCBuddy Link", copyLinkUrl)
                            statusMsg = true to copiedMsg
                        },
                        tone = ClashButtonTone.OAK,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.share_poster_copy_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ClashButton(
                        onClick = {
                            val bmp = renderedBitmap ?: return@ClashButton
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    ShareImageExporter.saveToGallery(context, bmp, filePrefix)
                                }
                                statusMsg = res.fold(
                                    onSuccess = { path -> true to "$savedMsg ($path)" },
                                    onFailure = { false to saveFailedMsg },
                                )
                            }
                        },
                        enabled = !rendering && renderedBitmap != null,
                        tone = ClashButtonTone.EMERALD,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.share_poster_save),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    ClashButton(
                        onClick = {
                            val bmp = renderedBitmap ?: return@ClashButton
                            val promoLine = if (zh) {
                                "📱 由 CCBuddy 生成｜前往 GitHub 点 Star & 免费下载最新 APK：${ShareImageExporter.CCBUDDY_GITHUB_URL}"
                            } else {
                                "📱 Made with CCBuddy | Star & download latest APK on GitHub: ${ShareImageExporter.CCBUDDY_GITHUB_URL}"
                            }
                            val effectiveCaption = captionText?.takeIf { it.isNotBlank() }?.let { "$it\n\n$promoLine" } ?: promoLine
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    ShareImageExporter.shareImage(
                                        context = context,
                                        bitmap = bmp,
                                        prefix = filePrefix,
                                        chooserTitle = chooserTitle,
                                        captionText = effectiveCaption,
                                    )
                                }
                                res.onFailure {
                                    statusMsg = false to saveFailedMsg
                                }
                            }
                        },
                        enabled = !rendering && renderedBitmap != null,
                        tone = ClashButtonTone.GOLD,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.share_poster_btn),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
