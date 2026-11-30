package com.example.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object MinecraftLauncherHelper {
    const val MCPE_PACKAGE_NAME = "com.mojang.minecraftpe"

    fun isMinecraftInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    MCPE_PACKAGE_NAME,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(MCPE_PACKAGE_NAME, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Minecraft PE 0.14 does not support deep-link world-join URIs (`minecraft://?addExternalServer=...`
     * was introduced in much later Bedrock editions). The shortest reliable native flow on Android is:
     * 1) Start the local RakNet UDP 19132 LAN bridge so the remote room appears at the top of Play -> Worlds.
     * 2) Launch com.mojang.minecraftpe directly so the player only taps Play and selects the room.
     */
    fun launchMinecraftPe(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(MCPE_PACKAGE_NAME)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }
}
