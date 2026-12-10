package com.kuswa.clashtimer.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.BaseLayoutItem

data class InstalledClashClients(
    val hasGlobal: Boolean,
    val hasCn: Boolean,
)

data class LaunchResult(
    val success: Boolean,
    val message: String,
) {
    fun localizedMessage(@Suppress("UNUSED_PARAMETER") zh: Boolean = false): String = message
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
                    message = context.getString(R.string.launch_missing_cn_code),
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
                        message = context.getString(R.string.launch_opened_cn_base),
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
                        message = context.getString(R.string.launch_copied_cn_open, payloadToCopy),
                    )
                }
            }
            return LaunchResult(
                success = true,
                message = context.getString(R.string.launch_copied_cn),
            )
        }

        val url = item.copyUrl?.takeIf { it.isNotBlank() }
            ?: return LaunchResult(
                success = false,
                message = context.getString(R.string.launch_missing_global_base),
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
                    message = context.getString(R.string.launch_opened_global_base),
                )
            }
        }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(context, generic)) {
            LaunchResult(
                success = true,
                message = context.getString(R.string.launch_opened_base_link),
            )
        } else {
            LaunchResult(
                success = true,
                message = context.getString(R.string.launch_copied_base_link),
            )
        }
    }

    fun copyAndOpenArmy(context: Context, item: ArmyCompItem, preferCn: Boolean): LaunchResult {
        val rawUrl = item.copyUrl.trim()
        if (rawUrl.isEmpty()) {
            return LaunchResult(
                success = false,
                message = context.getString(R.string.launch_missing_army),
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
                    message = context.getString(
                        if (pkg == PKG_CN) R.string.launch_opened_cn_army else R.string.launch_opened_global_army,
                    ),
                )
            }
        }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(context, generic)) {
            LaunchResult(
                success = true,
                message = context.getString(R.string.launch_opened_army_link),
            )
        } else {
            LaunchResult(
                success = true,
                message = context.getString(R.string.launch_copied_army_link),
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
