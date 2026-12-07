package com.kuswa.clashtimer.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.BaseLayoutItem

data class InstalledClashClients(
    val hasGlobal: Boolean,
    val hasCn: Boolean,
)

data class LaunchResult(
    val success: Boolean,
    val messageZh: String,
    val messageEn: String,
) {
    fun localizedMessage(zh: Boolean): String = if (zh) messageZh else messageEn
}

object ClashDeepLinkLauncher {
    const val PKG_GLOBAL = "com.supercell.clashofclans"
    const val PKG_CN = "com.tencent.tmgp.supercell.clashofclans"

    fun detectInstalledClients(context: Context): InstalledClashClients {
        val pm = context.packageManager
        val hasGlobal = runCatching { pm.getPackageInfo(PKG_GLOBAL, 0); true }.getOrDefault(false)
        val hasCn = runCatching { pm.getPackageInfo(PKG_CN, 0); true }.getOrDefault(false)
        return InstalledClashClients(hasGlobal = hasGlobal, hasCn = hasCn)
    }

    fun defaultRegion(context: Context, isChineseLocale: Boolean): String {
        val clients = detectInstalledClients(context)
        return when {
            clients.hasCn && !clients.hasGlobal -> "cn"
            clients.hasGlobal && !clients.hasCn -> "global"
            isChineseLocale -> "cn"
            else -> "global"
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun copyAndOpenBase(context: Context, item: BaseLayoutItem): LaunchResult {
        val clients = detectInstalledClients(context)
        if (item.region == "cn") {
            val payloadToCopy = item.cnShortCode?.takeIf { it.isNotBlank() }
                ?: item.copyUrl?.takeIf { it.isNotBlank() }
            if (payloadToCopy.isNullOrBlank()) {
                return LaunchResult(
                    success = false,
                    messageZh = "该阵型暂缺国服复制口令或链接",
                    messageEn = "Missing CN layout code or link",
                )
            }
            copyToClipboard(context, "COC CN Layout", payloadToCopy)

            val url = item.copyUrl?.takeIf { it.isNotBlank() }
            if (url != null && clients.hasCn) {
                val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    setPackage(PKG_CN)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (tryStartActivity(context, targeted)) {
                    return LaunchResult(
                        success = true,
                        messageZh = "已唤起国服《部落冲突》并复制口令备用",
                        messageEn = "Opened CN Clash of Clans (code copied)",
                    )
                }
            }
            if (clients.hasCn) {
                val launch = context.packageManager.getLaunchIntentForPackage(PKG_CN)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launch != null && tryStartActivity(context, launch)) {
                    return LaunchResult(
                        success = true,
                        messageZh = "已复制国服阵型口令：$payloadToCopy，请在游戏编辑阵型处使用",
                        messageEn = "Copied CN layout code: $payloadToCopy",
                    )
                }
            }
            return LaunchResult(
                success = true,
                messageZh = "已复制国服阵型口令/链接，请打开《部落冲突》国服使用",
                messageEn = "CN layout code/link copied to clipboard",
            )
        }

        val url = item.copyUrl?.takeIf { it.isNotBlank() }
            ?: return LaunchResult(
                success = false,
                messageZh = "该阵型暂缺国际服链接",
                messageEn = "Missing Global layout URL",
            )
        copyToClipboard(context, "COC Global Layout", url)
        if (clients.hasGlobal) {
            val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(PKG_GLOBAL)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, targeted)) {
                return LaunchResult(
                    success = true,
                    messageZh = "正在打开国际服《部落冲突》导入阵型",
                    messageEn = "Opening Clash of Clans to import base",
                )
            }
        }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(context, generic)) {
            LaunchResult(
                success = true,
                messageZh = "已跳转导入链接（并复制到剪贴板备用）",
                messageEn = "Opened layout link (and copied backup)",
            )
        } else {
            LaunchResult(
                success = true,
                messageZh = "已复制阵型链接，请在游戏或浏览器中打开",
                messageEn = "Layout link copied to clipboard",
            )
        }
    }

    fun copyAndOpenArmy(context: Context, item: ArmyCompItem, preferCn: Boolean): LaunchResult {
        val rawUrl = item.copyUrl.trim()
        if (rawUrl.isEmpty()) {
            return LaunchResult(
                success = false,
                messageZh = "配兵链接为空",
                messageEn = "Missing army link",
            )
        }
        val clients = detectInstalledClients(context)
        val useCnClient = when {
            preferCn && clients.hasCn -> true
            !clients.hasGlobal && clients.hasCn -> true
            else -> false
        }
        val targetUrl = if (useCnClient) {
            rawUrl.replace("https://link.clashofclans.com/en?", "https://link.clashofclans.com/cn?")
        } else {
            rawUrl
        }
        copyToClipboard(context, "COC Army", targetUrl)

        val pkg = when {
            useCnClient && clients.hasCn -> PKG_CN
            clients.hasGlobal -> PKG_GLOBAL
            else -> null
        }
        if (pkg != null) {
            val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, targeted)) {
                return LaunchResult(
                    success = true,
                    messageZh = if (pkg == PKG_CN) "正在打开国服导入配兵" else "正在打开国际服导入配兵",
                    messageEn = "Opening Clash of Clans to copy army",
                )
            }
        }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(context, generic)) {
            LaunchResult(
                success = true,
                messageZh = "已跳转导入配兵（并复制到剪贴板）",
                messageEn = "Opened army link (copied to clipboard)",
            )
        } else {
            LaunchResult(
                success = true,
                messageZh = "已复制配兵链接，请在游戏内或浏览器粘贴打开",
                messageEn = "Army link copied to clipboard",
            )
        }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, intent)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
