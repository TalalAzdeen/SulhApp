package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WaqarCenter
import com.example.model.WaqarPurchaseOrder
import com.example.model.WaqarSector
import com.example.model.WaqarServicePackage
import com.example.ui.components.InteractiveMapView
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihGreenAccent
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaqarPurchaseScreen(
  selectedSectorId: String,
  sectors: List<WaqarSector>,
  centers: List<WaqarCenter>,
  packages: List<WaqarServicePackage>,
  onSelectSector: (String) -> Unit,
  onConfirmPurchase: (WaqarServicePackage, WaqarCenter, String, String, String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val currentSector = sectors.find { it.id == selectedSectorId } ?: sectors.first()
  
  // Find centers in the selected sector and sort by proximity (nearest first)
  val sectorCenters = centers
    .filter { it.sectorId == currentSector.id }
    .sortedBy { it.distanceKm }
  
  val nearestCenter = sectorCenters.firstOrNull() ?: centers.first()

  // Find packages available in this sector or matched to the nearest center
  val sectorPackages = packages.filter { it.sectorId == currentSector.id }
  val nearestPackage = sectorPackages.firstOrNull() ?: packages.first()

  var selectedPackageForPurchase by remember { mutableStateOf<WaqarServicePackage?>(null) }
  var showPurchaseSheet by remember { mutableStateOf(false) }
  var showSuccessDialog by remember { mutableStateOf(false) }
  var completedOrderInfo by remember { mutableStateOf<WaqarPurchaseOrder?>(null) }
  var showSectorMapView by remember { mutableStateOf(false) }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 32.dp)
    ) {
      // 1. Top Header & Breadcrumb
      item {
        Surface(
          color = SallihTealDark,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              IconButton(
                onClick = onBack,
                modifier = Modifier
                  .size(36.dp)
                  .testTag("btn_back_from_waqar")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "رجوع",
                  tint = Color.White
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "شراء خدمة من وقار",
                  color = Color.White,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "مطابقة فورية لأقرب مركز وأخصائي معتمد في قطاعك",
                  color = Color.White.copy(alpha = 0.8f),
                  fontSize = 11.sp
                )
              }
              // Active GPS badge
              Surface(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    tint = SallihGreenAccent,
                    modifier = Modifier.size(12.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "GPS نشط",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                  )
                }
              }
            }
          }
        }
      }

      // 2. Sector Selector Section (تحليل وتحديد القطاع)
      item {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = BorderStroke(1.dp, SallihSlate200),
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.LocationOn,
                  contentDescription = null,
                  tint = SallihTealPrimary,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "القطاع الجغرافي المحدد لطلب وقار:",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
              }
              Surface(
                color = SallihTealLight,
                shape = RoundedCornerShape(8.dp)
              ) {
                Text(
                  text = currentSector.coverageStatus,
                  fontSize = 10.sp,
                  color = SallihTealDark,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sector Tabs
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              items(sectors) { sector ->
                val isSelected = sector.id == currentSector.id
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = if (isSelected) SallihTealDark else SallihSlate100,
                  border = BorderStroke(
                    1.dp,
                    if (isSelected) SallihTealDark else SallihSlate200
                  ),
                  modifier = Modifier
                    .clickable { onSelectSector(sector.id) }
                    .testTag("sector_chip_${sector.id}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    if (sector.isUserCurrentSector) {
                      Box(
                        modifier = Modifier
                          .size(6.dp)
                          .clip(CircleShape)
                          .background(if (isSelected) SallihGreenAccent else SallihTealPrimary)
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                      text = sector.shortName,
                      fontSize = 11.5.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                      color = if (isSelected) Color.White else SallihSlate900
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // District coverage hint
            Surface(
              color = SallihSlate100,
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.Shield,
                  contentDescription = null,
                  tint = SallihTealDark,
                  modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = currentSector.description,
                  fontSize = 10.5.sp,
                  color = SallihSlate500,
                  modifier = Modifier.weight(1f)
                )
              }
            }
          }
        }
      }

      // 3. Highlighted Hero: "أقرب خدمة من وقار في قطاعك" (Nearest Waqar Service In Your Sector)
      item {
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(SallihGreenAccent)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "أقرب خدمة من وقار في قطاعك الآن",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )
            }
            Text(
              text = "يبعد ${nearestCenter.distanceKm} كم فقط",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = SallihTealPrimary
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SallihSurface),
            border = BorderStroke(1.5.dp, SallihTealContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              // Top tag & Center info
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                      color = SallihAmberLight,
                      shape = RoundedCornerShape(6.dp)
                    ) {
                      Text(
                        text = "★ الخدمة الأكثر توصية بالقطاع",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SallihAmberWarning,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                      color = SallihBlueLight,
                      shape = RoundedCornerShape(6.dp)
                    ) {
                      Text(
                        text = "وصول خلال ${nearestCenter.etaMinutes} دقائق",
                        fontSize = 10.sp,
                        color = SallihBlueSecondary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }

                  Spacer(modifier = Modifier.height(6.dp))

                  Text(
                    text = nearestPackage.titleAr,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihSlate900
                  )

                  Text(
                    text = "${nearestCenter.nameAr} • ${nearestCenter.district}",
                    fontSize = 11.sp,
                    color = SallihSlate500
                  )
                }

                // Price badge
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "${nearestPackage.priceSar.toInt()} ر.س",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihTealDark
                  )
                  nearestPackage.originalPriceSar?.let { orig ->
                    Text(
                      text = "${orig.toInt()} ر.س",
                      fontSize = 11.sp,
                      color = SallihSlate400,
                      textDecoration = TextDecoration.LineThrough
                    )
                  }
                  Text(
                    text = "شامل الضريبة والزيارة",
                    fontSize = 9.sp,
                    color = SallihSlate400
                  )
                }
              }

              Spacer(modifier = Modifier.height(10.dp))

              Text(
                text = nearestPackage.description,
                fontSize = 11.sp,
                color = SallihSlate500,
                lineHeight = 16.sp
              )

              Spacer(modifier = Modifier.height(10.dp))

              // Key Features in Nearest Waqar Package
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .background(SallihSlate100, RoundedCornerShape(8.dp))
                  .padding(10.dp)
              ) {
                nearestPackage.features.take(3).forEach { feat ->
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = SallihTealPrimary,
                      modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = feat,
                      fontSize = 10.5.sp,
                      color = SallihSlate900
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(12.dp))

              // Provider & Specialist badge
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(SallihTealLight),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Default.Verified,
                      contentDescription = null,
                      tint = SallihTealDark,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Column {
                    Text(
                      text = nearestCenter.supervisorName,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = SallihSlate900
                    )
                    Text(
                      text = "مرخص رسمياً (${nearestCenter.licenseNo})",
                      fontSize = 9.5.sp,
                      color = SallihSlate400
                    )
                  }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = SallihAmberWarning,
                    modifier = Modifier.size(13.dp)
                  )
                  Spacer(modifier = Modifier.width(2.dp))
                  Text(
                    text = "${nearestCenter.rating} (${nearestCenter.reviewsCount})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihSlate900
                  )
                }
              }

              Spacer(modifier = Modifier.height(14.dp))

              // Actions: Buy Waqar Now + Toggle Map
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Button(
                  onClick = {
                    selectedPackageForPurchase = nearestPackage
                    showPurchaseSheet = true
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("btn_buy_nearest_waqar_package")
                ) {
                  Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "شراء خدمة وقار الآن",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                  )
                }

                OutlinedButton(
                  onClick = { showSectorMapView = !showSectorMapView },
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, SallihTealDark),
                  modifier = Modifier
                    .height(44.dp)
                    .testTag("btn_toggle_sector_map")
                ) {
                  Icon(
                    imageVector = if (showSectorMapView) Icons.Default.DirectionsCar else Icons.Default.Map,
                    contentDescription = null,
                    tint = SallihTealDark,
                    modifier = Modifier.size(15.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (showSectorMapView) "إخفاء الخريطة" else "عرض بالخريطة",
                    fontSize = 11.sp,
                    color = SallihTealDark
                  )
                }
              }

              // Interactive Sector Map if toggled
              AnimatedVisibility(
                visible = showSectorMapView,
                enter = fadeIn(),
                exit = fadeOut()
              ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                  Text(
                    text = "مسار الوصول من ${nearestCenter.nameAr} إلى موقعك بالقطاع:",
                    fontSize = 10.5.sp,
                    color = SallihSlate500,
                    modifier = Modifier.padding(bottom = 6.dp)
                  )
                  InteractiveMapView(
                    districtName = currentSector.shortName,
                    destinationAddress = "${nearestCenter.nameAr} - ${nearestCenter.address}",
                    distanceKm = nearestCenter.distanceKm,
                    etaMinutes = nearestCenter.etaMinutes,
                    turnInstruction = "أقرب مسار وصول من مركز وقار بالقطاع إلى موقعك",
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(200.dp)
                      .clip(RoundedCornerShape(12.dp))
                  )
                }
              }
            }
          }
        }
      }

      // 4. Other Available Waqar Services in this Sector
      item {
        Spacer(modifier = Modifier.height(16.dp))
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "جميع باقات وقار المتوفرة في ${currentSector.shortName}",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = SallihSlate900
            )
            Text(
              text = "${sectorPackages.size} باقات معتمدة",
              fontSize = 10.5.sp,
              color = SallihSlate500
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
        }
      }

      items(sectorPackages.filter { it.id != nearestPackage.id }) { pkg ->
        val center = centers.find { it.id == pkg.providerCenterId } ?: nearestCenter
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = BorderStroke(1.dp, SallihSlate200),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = pkg.titleAr,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
                Text(
                  text = "${center.nameAr} • تبعد ${pkg.distanceKm} كم",
                  fontSize = 10.5.sp,
                  color = SallihSlate500
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${pkg.priceSar.toInt()} ر.س",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihTealDark
                )
                Text(
                  text = "${pkg.durationMinutes} دقيقة",
                  fontSize = 9.5.sp,
                  color = SallihSlate400
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = pkg.description,
              fontSize = 10.5.sp,
              color = SallihSlate500,
              maxLines = 2
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.Security,
                  contentDescription = null,
                  tint = SallihTealPrimary,
                  modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = pkg.warranty,
                  fontSize = 9.5.sp,
                  color = SallihTealDark
                )
              }

              Button(
                onClick = {
                  selectedPackageForPurchase = pkg
                  showPurchaseSheet = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .height(36.dp)
                  .testTag("btn_buy_pkg_${pkg.id}")
              ) {
                Text(
                  text = "شراء الباقة",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White
                )
              }
            }
          }
        }
      }

      // 5. Certified Waqar Centers Directory in Sector
      item {
        Spacer(modifier = Modifier.height(16.dp))
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = BorderStroke(1.dp, SallihSlate200),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.VolunteerActivism,
                contentDescription = null,
                tint = SallihTealDark,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "مراكز وقار المعتمدة في ${currentSector.nameAr}:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            sectorCenters.forEach { center ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(
                    text = center.nameAr,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SallihSlate900
                  )
                  Text(
                    text = "${center.address} • ${center.distanceKm} كم",
                    fontSize = 10.sp,
                    color = SallihSlate500
                  )
                }
                Surface(
                  color = if (center.isOnline) SallihTealLight else SallihSlate100,
                  shape = RoundedCornerShape(6.dp)
                ) {
                  Text(
                    text = if (center.isOnline) "متاح فورياً" else "مزدحم",
                    fontSize = 9.5.sp,
                    color = if (center.isOnline) SallihTealDark else SallihSlate500,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                  )
                }
              }
              HorizontalDivider(color = SallihSlate200, thickness = 0.5.dp)
            }
          }
        }
      }
    }

    // Purchase Bottom Sheet Modal
    if (showPurchaseSheet && selectedPackageForPurchase != null) {
      val pkg = selectedPackageForPurchase!!
      val center = centers.find { it.id == pkg.providerCenterId } ?: nearestCenter
      
      var clientNameInput by remember { mutableStateOf("سعود الشمري") }
      var clientPhoneInput by remember { mutableStateOf("0558901234") }
      var clientDistrictInput by remember { mutableStateOf(currentSector.districts.firstOrNull() ?: "حي النرجس") }
      var clientNotesInput by remember { mutableStateOf("طلب خدمة وقار للمستفيد بالمنزل مع التقرير الصحي") }
      var selectedPaymentOption by remember { mutableStateOf("مدى / Apple Pay") }

      ModalBottomSheet(
        onDismissRequest = { showPurchaseSheet = false },
        sheetState = sheetState,
        containerColor = SallihSurface,
        dragHandle = {
          Box(
            modifier = Modifier
              .padding(vertical = 8.dp)
              .width(36.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(SallihSlate200)
          )
        }
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text(
                text = "تأكيد شراء خدمة من وقار",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )
              Text(
                text = "القطاع: ${currentSector.nameAr} • أقرب مركز: ${center.nameAr}",
                fontSize = 10.5.sp,
                color = SallihTealDark
              )
            }
            Text(
              text = "${pkg.priceSar.toInt()} ر.س",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = SallihTealPrimary
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Surface(
            color = SallihSlate100,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = pkg.titleAr,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )
              Text(
                text = "مدة الجلسة / الزيارة: ${pkg.durationMinutes} دقيقة • ضمان وقار الذهبي",
                fontSize = 10.sp,
                color = SallihSlate500
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Form fields
          OutlinedTextField(
            value = clientNameInput,
            onValueChange = { clientNameInput = it },
            label = { Text("اسم المستفيد / طالب الخدمة", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SallihTealPrimary,
              unfocusedBorderColor = SallihSlate200
            )
          )

          Spacer(modifier = Modifier.height(6.dp))

          OutlinedTextField(
            value = clientPhoneInput,
            onValueChange = { clientPhoneInput = it },
            label = { Text("رقم الجوال للتواصل", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SallihTealPrimary,
              unfocusedBorderColor = SallihSlate200
            )
          )

          Spacer(modifier = Modifier.height(6.dp))

          OutlinedTextField(
            value = clientDistrictInput,
            onValueChange = { clientDistrictInput = it },
            label = { Text("الحي والموقع بالقطاع", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SallihTealPrimary,
              unfocusedBorderColor = SallihSlate200
            )
          )

          Spacer(modifier = Modifier.height(10.dp))

          // Payment Selection
          Text(
            text = "طريقة الدفع المعتمدة:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = SallihSlate900
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf("مدى / Apple Pay", "بطاقة ائتمانية", "سداد وقار").forEach { method ->
              val isSelected = selectedPaymentOption == method
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) SallihTealLight else SallihSurface,
                border = BorderStroke(
                  1.dp,
                  if (isSelected) SallihTealPrimary else SallihSlate200
                ),
                modifier = Modifier
                  .weight(1f)
                  .clickable { selectedPaymentOption = method }
              ) {
                Text(
                  text = method,
                  fontSize = 10.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  color = if (isSelected) SallihTealDark else SallihSlate900,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.padding(vertical = 8.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // Confirm Purchase Button
          Button(
            onClick = {
              val orderId = "WQR-${(100000..999999).random()}"
              completedOrderInfo = WaqarPurchaseOrder(
                orderId = orderId,
                packageTitle = pkg.titleAr,
                sectorName = currentSector.nameAr,
                centerName = center.nameAr,
                priceSar = pkg.priceSar,
                customerName = clientNameInput,
                customerPhone = clientPhoneInput,
                district = clientDistrictInput,
                scheduledTime = "فوري - خلال ${center.etaMinutes} دقائق",
                status = "تم الشراء وتعيين أخصائي وقار",
                paymentMethod = selectedPaymentOption,
                isConfirmed = true,
                trackingCode = orderId,
                specialistName = center.supervisorName
              )
              onConfirmPurchase(pkg, center, clientNameInput, clientPhoneInput, clientDistrictInput)
              showPurchaseSheet = false
              showSuccessDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("btn_confirm_purchase_submit")
          ) {
            Icon(
              imageVector = Icons.Default.CheckCircle,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "إتمام شراء خدمة وقار (${pkg.priceSar.toInt()} ر.س)",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }

          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }

    // Success Purchase Alert Sheet / Dialog
    if (showSuccessDialog && completedOrderInfo != null) {
      val order = completedOrderInfo!!
      Surface(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.55f))
          .clickable { showSuccessDialog = false },
        color = Color.Transparent
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxSize()
        ) {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SallihSurface),
            modifier = Modifier
              .fillMaxWidth(0.9f)
              .padding(16.dp)
              .clickable(enabled = false) {}
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(54.dp)
                  .clip(CircleShape)
                  .background(SallihGreenAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = SallihGreenAccent,
                  modifier = Modifier.size(32.dp)
                )
              }

              Spacer(modifier = Modifier.height(12.dp))

              Text(
                text = "تم شراء خدمة وقار بنجاح!",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )

              Text(
                text = "رمز التتبع: ${order.trackingCode}",
                fontSize = 11.5.sp,
                color = SallihTealDark,
                fontWeight = FontWeight.Bold
              )

              Spacer(modifier = Modifier.height(12.dp))

              Surface(
                color = SallihSlate100,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(text = "الباقة:", fontSize = 10.5.sp, color = SallihSlate500)
                    Text(text = order.packageTitle, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(text = "أقرب مركز:", fontSize = 10.5.sp, color = SallihSlate500)
                    Text(text = order.centerName, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = SallihTealDark)
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(text = "المستفيد:", fontSize = 10.5.sp, color = SallihSlate500)
                    Text(text = "${order.customerName} (${order.district})", fontSize = 10.5.sp, color = SallihSlate900)
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(text = "المبلغ المسدد:", fontSize = 10.5.sp, color = SallihSlate500)
                    Text(text = "${order.priceSar.toInt()} ر.س (${order.paymentMethod})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SallihGreenAccent)
                  }
                }
              }

              Spacer(modifier = Modifier.height(14.dp))

              Text(
                text = "تم إرسال إشعار فوري لأقرب مركز وفريق رعاية في قطاعك للانطلاق مباشرة.",
                fontSize = 10.sp,
                color = SallihSlate500,
                textAlign = TextAlign.Center
              )

              Spacer(modifier = Modifier.height(16.dp))

              Button(
                onClick = {
                  showSuccessDialog = false
                  onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(42.dp)
                  .testTag("btn_close_waqar_success_dialog")
              ) {
                Text(
                  text = "متابعة الطلب في الرئيسية",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White
                )
              }
            }
          }
        }
      }
    }
  }
}
