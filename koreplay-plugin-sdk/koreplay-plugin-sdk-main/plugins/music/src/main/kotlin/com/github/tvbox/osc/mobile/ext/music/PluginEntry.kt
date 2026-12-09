package com.github.tvbox.osc.mobile.ext.music

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.mobile.extension.ExtensionPage
import com.github.tvbox.osc.mobile.extension.ExtensionRegistry
import com.github.tvbox.osc.mobile.extension.MobileExtension
import com.github.tvbox.osc.mobile.extension.NavTab
import com.github.tvbox.osc.mobile.extension.SettingsEntry

/**
 * YOYO 音乐插件入口。
 * 登记底部导航 Tab 和设置入口。
 * 所有 icon 使用 host 已导出的 Outlined 变体，不使用 Filled。
 */
class PluginEntry : MobileExtension {
    override fun register(registry: ExtensionRegistry) {
        // 底部导航 Tab — 直接加载音乐页面
        registry.navTab(
            NavTab(
                id = "music.tab.player",
                label = "音乐",
                icon = Icons.Outlined.Home,
                activeIcon = Icons.Outlined.Home,
                order = 70,
                visible = { true },
                content = { bottomPadding -> MusicScreen(bottomPadding) }
            )
        )

        // 设置入口 — 备用入口
        registry.settingsEntry(
            SettingsEntry(
                id = "music.settings.entry",
                group = "其他",
                title = "YOYO 音乐",
                icon = Icons.Outlined.Search,
                iconColor = Color(0xFF4CD41F),
                order = 30,
                value = {
                    try {
                        val state = MusicService.stateJson()
                        if (state.contains("\"has\":true")) "正在播放" else null
                    } catch (e: Exception) { null }
                },
                onClick = { navigator -> navigator.openPage(PAGE_ID) }
            )
        )

        // 独立页面 — 从设置跳转用
        registry.page(
            ExtensionPage(
                id = PAGE_ID,
                wallpaper = false
            ) { onBack -> MusicScreen(0.dp, onBack) }
        )
    }

    companion object {
        const val PAGE_ID = "music.page.main"
    }
}
