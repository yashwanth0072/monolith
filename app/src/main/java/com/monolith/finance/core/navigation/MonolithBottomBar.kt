package com.monolith.finance.core.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monolith.finance.core.designsystem.MonolithColors

@Composable
fun MonolithBottomBar(
    selectedTab: String?,
    onSelectTab: (route: String) -> Unit,
    onAdd: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MonolithColors.Surface.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, MonolithColors.Outline),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BottomTab(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    selected = selectedTab == Routes.HOME,
                    onClick = { onSelectTab(Routes.HOME) },
                    modifier = Modifier.weight(1f),
                )
                BottomTab(
                    label = "Goals",
                    icon = Icons.Rounded.Flag,
                    selected = selectedTab == Routes.GOALS,
                    onClick = { onSelectTab(Routes.GOALS) },
                    modifier = Modifier.weight(1f),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        onClick = onAdd,
                        shape = CircleShape,
                        color = MonolithColors.PrimaryText,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add transaction",
                                tint = MonolithColors.OnPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MonolithColors.SecondaryText,
                    )
                }
                BottomTab(
                    label = "Reports",
                    icon = Icons.Rounded.BarChart,
                    selected = selectedTab == Routes.REPORTS,
                    onClick = { onSelectTab(Routes.REPORTS) },
                    modifier = Modifier.weight(1f),
                )
                BottomTab(
                    label = "More",
                    icon = Icons.Rounded.MoreHoriz,
                    selected = selectedTab == Routes.MORE,
                    onClick = { onSelectTab(Routes.MORE) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) MonolithColors.PrimaryText else MonolithColors.MutedText
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            color = if (selected) MonolithColors.SurfaceElevated else Color.Transparent,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 10.sp,
                    ),
                    color = tint,
                )
            }
        }
    }
}
