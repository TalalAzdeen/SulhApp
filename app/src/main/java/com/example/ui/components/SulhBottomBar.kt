package com.example.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SallihRedError
import com.example.ui.theme.SallihSlate500
import com.example.ui.theme.SallihSurface
import com.example.ui.theme.SallihTealLight
import com.example.ui.theme.SallihTealPrimary

data class NavTabItem(
  val label: String,
  val icon: ImageVector,
  val badgeCount: Int = 0,
  val tag: String
)

@Composable
fun SulhBottomBar(
  selectedTab: Int,
  onTabSelected: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val tabs = listOf(
    NavTabItem("الرئيسية", Icons.Default.Dashboard, 0, "nav_tab_dashboard"),
    NavTabItem("الطلبات", Icons.Default.Assignment, 2, "nav_tab_orders"),
    NavTabItem("خدماتي", Icons.Default.Handyman, 0, "nav_tab_services"),
    NavTabItem("حسابي", Icons.Default.Person, 0, "nav_tab_profile")
  )

  NavigationBar(
    modifier = modifier,
    containerColor = SallihSurface,
    tonalElevation = 8.dp
  ) {
    tabs.forEachIndexed { index, item ->
      val selected = selectedTab == index
      NavigationBarItem(
        selected = selected,
        onClick = { onTabSelected(index) },
        icon = {
          BadgedBox(
            badge = {
              if (item.badgeCount > 0) {
                Badge(
                  containerColor = SallihRedError,
                  contentColor = Color.White
                ) {
                  Text(text = item.badgeCount.toString(), fontSize = 9.sp)
                }
              }
            }
          ) {
            Icon(
              imageVector = item.icon,
              contentDescription = item.label,
              modifier = Modifier.size(20.dp)
            )
          }
        },
        label = {
          Text(
            text = item.label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
          )
        },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = SallihTealPrimary,
          selectedTextColor = SallihTealPrimary,
          indicatorColor = SallihTealLight,
          unselectedIconColor = SallihSlate500,
          unselectedTextColor = SallihSlate500
        ),
        modifier = Modifier.testTag(item.tag)
      )
    }
  }
}
