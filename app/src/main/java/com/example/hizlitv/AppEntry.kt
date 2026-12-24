package com.example.hizlitv

import android.content.ComponentName
import android.content.pm.ResolveInfo

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isLeanback: Boolean,
    val resolveInfo: ResolveInfo
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)
}

sealed class DockItem {
    abstract val id: String
    abstract val label: String

    data class LiveTvShortcut(val targetPackage: String) : DockItem() {
        override val id: String = "__live_tv__"
        override val label: String = "Canlı TV"
    }

    data class AppShortcut(val app: AppEntry, val isPinned: Boolean) : DockItem() {
        override val id: String = app.packageName
        override val label: String = app.label
    }

    data object SettingsShortcut : DockItem() {
        override val id: String = "__settings__"
        override val label: String = "Ayarlar"
    }
}
