package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihRedError
import com.example.ui.theme.SallihSlate100
import com.example.ui.theme.SallihSlate200
import com.example.ui.theme.SallihSlate400
import com.example.ui.theme.SallihSlate500
import com.example.ui.theme.SallihSlate900
import com.example.ui.theme.SallihSurface
import com.example.ui.theme.SallihTealContainer
import com.example.ui.theme.SallihTealDark
import com.example.ui.theme.SallihTealLight
import com.example.ui.theme.SallihTealPrimary

/**
 * Realistic Interactive Map View Component for Technician Navigation & Tracking.
 * Displays interactive city street layout, blocks, green zones, GPS polyline route,
 * pulsing technician vehicle marker, destination pin, and real-time navigation HUD.
 * Structured modularly for plug-and-play SDK integration (Google Maps / MapLibre).
 */
@Composable
fun InteractiveMapView(
  districtName: String = "حي النرجس",
  destinationAddress: String = "فيلا 42، شارع القادسية",
  distanceKm: Double = 3.8,
  etaMinutes: Int = 14,
  currentStreetName: String = "طريق الأمير سعود بن مقرن",
  turnInstruction: String = "بعد 350 متر انعطف يميناً إلى شارع القادسية",
  speedKmH: Int = 42,
  isClientView: Boolean = false,
  modifier: Modifier = Modifier
) {
  var zoomLevel by remember { mutableFloatStateOf(1f) }
  var mapTypeSatellite by remember { mutableStateOf(false) }

  // Animated pulse radar for GPS technician marker
  val infiniteTransition = rememberInfiniteTransition(label = "pulse_radar")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = 2.4f,
    animationSpec = infiniteRepeatable(
      animation = tween(1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "pulse_scale"
  )
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.7f,
    targetValue = 0.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "pulse_alpha"
  )

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = SallihSurface),
    border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("interactive_map_card")
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // 1. Navigation Turn-By-Turn HUD (Header)
      Surface(
        color = SallihTealDark,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(SallihTealPrimary),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = "الاتجاه",
                tint = Color.White,
                modifier = Modifier
                  .size(18.dp)
                  .rotate(45f)
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = turnInstruction,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
              )
              Text(
                text = "$currentStreetName • $districtName",
                fontSize = 9.5.sp,
                color = SallihTealLight.copy(alpha = 0.9f)
              )
            }
          }

          // Live ETA badge
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihTealPrimary
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "$etaMinutes دقيقة",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }
          }
        }
      }

      // 2. Realistic 2D Map Canvas Layout
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(200.dp)
          .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
          .background(if (mapTypeSatellite) Color(0xFF1E293B) else Color(0xFFF1F5F9))
          .testTag("map_canvas_container")
      ) {
        // Detailed Map Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height

          val bgParkColor = if (mapTypeSatellite) Color(0xFF1E3A2F) else Color(0xFFDCFCE7)
          val blockColor = if (mapTypeSatellite) Color(0xFF334155) else Color(0xFFFFFFFF)
          val roadColor = if (mapTypeSatellite) Color(0xFF475569) else Color(0xFFE2E8F0)
          val majorRoadColor = if (mapTypeSatellite) Color(0xFF64748B) else Color(0xFFCBD5E1)

          // 1) City blocks & Residential buildings
          drawRoundRect(
            color = bgParkColor,
            topLeft = Offset(w * 0.04f, h * 0.08f),
            size = Size(w * 0.22f, h * 0.35f),
            cornerRadius = CornerRadius(8f, 8f)
          )
          drawRoundRect(
            color = blockColor,
            topLeft = Offset(w * 0.32f, h * 0.08f),
            size = Size(w * 0.28f, h * 0.35f),
            cornerRadius = CornerRadius(6f, 6f)
          )
          drawRoundRect(
            color = blockColor,
            topLeft = Offset(w * 0.66f, h * 0.08f),
            size = Size(w * 0.30f, h * 0.35f),
            cornerRadius = CornerRadius(6f, 6f)
          )

          drawRoundRect(
            color = blockColor,
            topLeft = Offset(w * 0.04f, h * 0.58f),
            size = Size(w * 0.25f, h * 0.34f),
            cornerRadius = CornerRadius(6f, 6f)
          )
          drawRoundRect(
            color = bgParkColor,
            topLeft = Offset(w * 0.35f, h * 0.58f),
            size = Size(w * 0.26f, h * 0.34f),
            cornerRadius = CornerRadius(8f, 8f)
          )
          drawRoundRect(
            color = blockColor,
            topLeft = Offset(w * 0.68f, h * 0.58f),
            size = Size(w * 0.28f, h * 0.34f),
            cornerRadius = CornerRadius(6f, 6f)
          )

          // 2) Secondary Streets grid
          drawRect(
            color = roadColor,
            topLeft = Offset(w * 0.27f, 0f),
            size = Size(w * 0.045f, h)
          )
          drawRect(
            color = roadColor,
            topLeft = Offset(w * 0.62f, 0f),
            size = Size(w * 0.045f, h)
          )
          drawRect(
            color = roadColor,
            topLeft = Offset(0f, h * 0.46f),
            size = Size(w, h * 0.09f)
          )

          // Major Arterial Highway (Anas Bin Malik / Prince Saud bin Muqrin)
          val majorRoadPath = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.3f, h * 0.85f, w * 0.65f, h * 0.76f, w, h * 0.80f)
          }
          drawPath(
            path = majorRoadPath,
            color = majorRoadColor,
            style = Stroke(width = 24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          // 3) GPS Navigation Route Polyline (Teal glowing path with direction pulse)
          val routePath = Path().apply {
            // Start at Technician position (bottom-right / middle)
            moveTo(w * 0.20f, h * 0.74f)
            // Route up the main road
            lineTo(w * 0.29f, h * 0.50f)
            // Turn along street
            lineTo(w * 0.64f, h * 0.50f)
            // Turn down to client location
            lineTo(w * 0.64f, h * 0.25f)
            lineTo(w * 0.78f, h * 0.24f)
          }

          // Route outer glow / shadow
          drawPath(
            path = routePath,
            color = Color(0x3300897B),
            style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
          )
          // Route main solid body
          drawPath(
            path = routePath,
            color = Color(0xFF00897B),
            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
          )
          // Route dashed center line for realistic navigation look
          drawPath(
            path = routePath,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(
              width = 2f,
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
          )

          // 4) Technician Radar Pulse Effect on Map
          val techPos = Offset(w * 0.20f, h * 0.74f)
          drawCircle(
            color = Color(0xFF00897B).copy(alpha = pulseAlpha),
            radius = 28f * pulseScale,
            center = techPos
          )
        }

        // --- Overlay Map Elements ---

        // Street Name Tags on Map
        Surface(
          shape = RoundedCornerShape(4.dp),
          color = SallihSurface.copy(alpha = 0.88f),
          border = androidx.compose.foundation.BorderStroke(0.5.dp, SallihSlate200),
          modifier = Modifier
            .align(Alignment.Center)
            .padding(bottom = 60.dp)
        ) {
          Text(
            text = "طريق الأمير سعود بن مقرن",
            fontSize = 9.sp,
            color = SallihSlate500,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        Surface(
          shape = RoundedCornerShape(4.dp),
          color = SallihSurface.copy(alpha = 0.88f),
          border = androidx.compose.foundation.BorderStroke(0.5.dp, SallihSlate200),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 12.dp, end = 16.dp)
        ) {
          Text(
            text = "طريق أنس بن مالك",
            fontSize = 9.sp,
            color = SallihSlate500,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        // Technician Location Marker (Vehicle Pin)
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 55.dp, bottom = 32.dp),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = CircleShape,
            color = SallihTealPrimary,
            shadowElevation = 4.dp,
            border = androidx.compose.foundation.BorderStroke(2.dp, Color.White),
            modifier = Modifier.size(30.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = "موقع الفني",
                tint = Color.White,
                modifier = Modifier
                  .size(16.dp)
                  .rotate(35f)
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = SallihTealDark,
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 32.dp)
          ) {
            Text(
              text = if (isClientView) "كابتن عبدالله" else "موقعك (الفني)",
              fontSize = 8.5.sp,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
          }
        }

        // Client Destination Pin (Red Location Pin)
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = 55.dp, top = 28.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
              shape = CircleShape,
              color = SallihRedError,
              shadowElevation = 4.dp,
              border = androidx.compose.foundation.BorderStroke(2.dp, Color.White),
              modifier = Modifier.size(28.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.LocationOn,
                  contentDescription = "وجهة العميل",
                  tint = Color.White,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = SallihSlate900,
              modifier = Modifier.padding(top = 2.dp)
            ) {
              Text(
                text = "موقع العميل",
                fontSize = 8.5.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
              )
            }
          }
        }

        // Map Float Controls (Zoom In/Out, Recenter, Layer)
        Column(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihSurface,
            shadowElevation = 3.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
            modifier = Modifier.size(32.dp)
          ) {
            IconButton(
              onClick = { zoomLevel = (zoomLevel + 0.2f).coerceAtMost(2f) },
              modifier = Modifier.fillMaxSize()
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "تكبير",
                tint = SallihTealPrimary,
                modifier = Modifier.size(16.dp)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihSurface,
            shadowElevation = 3.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
            modifier = Modifier.size(32.dp)
          ) {
            IconButton(
              onClick = { zoomLevel = (zoomLevel - 0.2f).coerceAtLeast(0.8f) },
              modifier = Modifier.fillMaxSize()
            ) {
              Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "تصغير",
                tint = SallihTealPrimary,
                modifier = Modifier.size(16.dp)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihSurface,
            shadowElevation = 3.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
            modifier = Modifier.size(32.dp)
          ) {
            IconButton(
              onClick = { mapTypeSatellite = !mapTypeSatellite },
              modifier = Modifier.fillMaxSize()
            ) {
              Icon(
                imageVector = Icons.Default.Layers,
                contentDescription = "نوع الخريطة",
                tint = SallihTealPrimary,
                modifier = Modifier.size(16.dp)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihSurface,
            shadowElevation = 3.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
            modifier = Modifier.size(32.dp)
          ) {
            IconButton(
              onClick = { zoomLevel = 1f },
              modifier = Modifier.fillMaxSize()
            ) {
              Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "توسيط الموقع",
                tint = SallihTealPrimary,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }

        // Live Speedometer and Route Stats Pill (Bottom Floating Overlay)
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = SallihSurface.copy(alpha = 0.95f),
          shadowElevation = 4.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = null,
                tint = SallihTealPrimary,
                modifier = Modifier.size(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "$speedKmH كم/س",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SallihTealDark
              )
            }

            Text(
              text = "•",
              color = SallihSlate400,
              fontSize = 11.sp
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "المتبقي: $distanceKm كم",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SallihSlate900
              )
            }

            Text(
              text = "•",
              color = SallihSlate400,
              fontSize = 11.sp
            )

            Text(
              text = "حركة السير: سالكة",
              fontSize = 10.sp,
              color = Color(0xFF10B981),
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}
