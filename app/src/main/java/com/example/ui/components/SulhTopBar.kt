package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TechnicianStatus
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihGreenAccent
import com.example.ui.theme.SallihTealDark
import com.example.ui.theme.SallihTealPrimary
import com.example.ui.theme.SulhPrimary
import com.example.ui.theme.SulhPrimaryDark
import com.example.ui.theme.SulhSuccess

@Composable
fun SulhTopBar(
  technicianName: String,
  profession: String,
  status: TechnicianStatus,
  onStatusClick: () -> Unit,
  onOpenScreenSwitcher: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = SallihTealDark,
    shadowElevation = 3.dp
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // App Identity & Status
        Row(
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "و",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp
            )
          }

          Spacer(modifier = Modifier.width(8.dp))

          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = technicianName,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
              )
              Spacer(modifier = Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = "موثق",
                tint = Color(0xFF6EE7B7),
                modifier = Modifier.size(14.dp)
              )
            }
            Text(
              text = profession,
              color = Color.White.copy(alpha = 0.85f),
              fontSize = 10.5.sp
            )
          }
        }

        // Actions: Quick Status Pill + Screen Switcher (70 الواجهات)
        Row(verticalAlignment = Alignment.CenterVertically) {
          // Status Pill
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(status.colorHex).copy(alpha = 0.25f),
            modifier = Modifier
              .clickable { onStatusClick() }
              .testTag("status_toggle_pill")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(Color(status.colorHex))
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = status.titleAr,
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Spacer(modifier = Modifier.width(4.dp))

          // 70 الواجهات Quick Switcher Button
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.18f),
            modifier = Modifier
              .clickable { onOpenScreenSwitcher() }
              .testTag("screens_switcher_btn")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.GridView,
                contentDescription = "عرض الواجهات",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "الواجهات ٧٠",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }
  }
}
