package com.glassous.khavit.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glassous.glescompose.navigation.SecondarySharedOrigin

@Immutable
enum class KhavitOrigin(
    override val containerKey: String,
    override val titleKey: String?,
    override val cornerRadius: Dp,
    override val scaleOriginContent: Boolean = true,
) : SecondarySharedOrigin {
    COMPOSE_DOCK("dock_compose", null, 28.dp, scaleOriginContent = false),
    SETTINGS_ENTRY("entry_settings", "title_settings", 16.dp),
    ADMIN_ENTRY("entry_admin", "title_admin", 16.dp),
    ;

    override val id: String get() = name
}

sealed interface KhavitDestination {
    data object Reader : KhavitDestination
    data object Compose : KhavitDestination
    data object Settings : KhavitDestination
    data object Admin : KhavitDestination
}
