package com.example.focus

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

data class BlockableApp(
    val packageName: String,
    val label: String,
    val isInstalled: Boolean,
    val isPreset: Boolean,
)

object FocusHelper {
    private val presetDistractions = listOf(
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok (Asia)",
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube",
        "com.twitter.android" to "X (Twitter)",
        "com.facebook.katana" to "Facebook",
        "com.whatsapp" to "WhatsApp",
        "com.discord" to "Discord",
        "com.reddit.frontpage" to "Reddit",
        "com.shopee.id" to "Shopee",
        "com.mobile.legends" to "Mobile Legends",
    )

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun resolveAppLabel(context: Context, packageName: String): String {
        presetDistractions.firstOrNull { it.first == packageName }?.let { return it.second }
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }

    fun loadBlockableApps(
        context: Context,
        customBlockedPackages: Set<String>,
    ): List<BlockableApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        val installedMap = installed
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                pkg to label
            }
            .toMap()

        val result = linkedMapOf<String, BlockableApp>()

        // Popular distractions first so users can configure TikTok, Instagram, etc. immediately
        presetDistractions.forEach { (pkg, fallbackLabel) ->
            val label = installedMap[pkg] ?: fallbackLabel
            result[pkg] = BlockableApp(
                packageName = pkg,
                label = label,
                isInstalled = pkg in installedMap,
                isPreset = true,
            )
        }

        // Any custom packages added manually by user
        customBlockedPackages.forEach { pkg ->
            if (pkg !in result) {
                result[pkg] = BlockableApp(
                    packageName = pkg,
                    label = installedMap[pkg] ?: resolveAppLabel(context, pkg),
                    isInstalled = pkg in installedMap,
                    isPreset = false,
                )
            }
        }

        // Other installed launcher apps on device
        installedMap.entries
            .sortedBy { it.value.lowercase() }
            .forEach { (pkg, label) ->
                if (pkg !in result) {
                    result[pkg] = BlockableApp(
                        packageName = pkg,
                        label = label,
                        isInstalled = true,
                        isPreset = false,
                    )
                }
            }

        return result.values.toList()
    }
}
