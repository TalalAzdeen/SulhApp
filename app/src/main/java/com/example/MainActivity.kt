package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.TechnicianStatus
import com.example.ui.SulhViewModel
import com.example.ui.components.ScreenSwitcherSheet
import com.example.ui.components.SulhBottomBar
import com.example.ui.components.SulhTopBar
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.ChatAndSupportScreen
import com.example.ui.screens.ClientSimulationScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrderExecutionScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.ProfileAndVerificationScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.WaqarPurchaseScreen
import com.example.ui.theme.SallihGreenAccent
import com.example.ui.theme.SallihSlate900
import com.example.ui.theme.SallihTealDark
import com.example.ui.theme.SulhPrimary
import com.example.ui.theme.SulhPrimaryDark
import com.example.ui.theme.SulhTechnicianTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      SulhTechnicianTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
          SulhMainApp()
        }
      }
    }
  }
}

@Composable
fun SulhMainApp(viewModel: SulhViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsState()

  // Handle Android Back key
  BackHandler(enabled = state.activeScreenId != "S26_DASHBOARD" || state.selectedTab != 0) {
    if (state.activeScreenId != "S26_DASHBOARD") {
      viewModel.setScreen("S26_DASHBOARD")
    } else if (state.selectedTab != 0) {
      viewModel.setTab(0)
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = {
      SulhTopBar(
        technicianName = state.technicianName,
        profession = state.technicianProfession,
        status = state.technicianStatus,
        onStatusClick = {
          val next = when (state.technicianStatus) {
            TechnicianStatus.AVAILABLE -> TechnicianStatus.BUSY
            TechnicianStatus.BUSY -> TechnicianStatus.OFF_DUTY
            TechnicianStatus.OFF_DUTY -> TechnicianStatus.AVAILABLE
            TechnicianStatus.VACATION -> TechnicianStatus.AVAILABLE
          }
          viewModel.setTechnicianStatus(next)
        },
        onOpenScreenSwitcher = { viewModel.toggleScreenSwitcher(true) }
      )
    },
    bottomBar = {
      // Show bottom bar when on main tabs
      if (!state.activeScreenId.startsWith("C0") && state.activeScreenId != "S41_EN_ROUTE_MAP") {
        SulhBottomBar(
          selectedTab = state.selectedTab,
          onTabSelected = { tab ->
            viewModel.setTab(tab)
            viewModel.setScreen("S26_DASHBOARD")
          }
        )
      }
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      // Main Body content routing
      when {
        state.activeScreenId == "S_WAQAR_PURCHASE" -> {
          WaqarPurchaseScreen(
            selectedSectorId = state.selectedWaqarSectorId,
            sectors = state.waqarSectors,
            centers = state.waqarCenters,
            packages = state.waqarPackages,
            onSelectSector = { sectorId -> viewModel.selectWaqarSector(sectorId) },
            onConfirmPurchase = { pkg, center, name, phone, district ->
              viewModel.confirmWaqarPurchase(pkg, center, name, phone, district)
            },
            onBack = { viewModel.setScreen("S26_DASHBOARD") }
          )
        }

        state.activeScreenId.startsWith("C0") -> {
          ClientSimulationScreen(
            state = state,
            onApproveExtraWork = { orderId ->
              val extraId = state.orders.find { it.id == orderId }?.extraWorks?.firstOrNull()?.id ?: ""
              viewModel.simulateClientApproveExtraWork(orderId, extraId)
            },
            onPayInvoice = { orderId ->
              viewModel.collectPayment(orderId, "مدى / Apple Pay (سداد العميل)")
            },
            onSubmitRating = { rating, review ->
              viewModel.dismissBanner()
              viewModel.setScreen("S26_DASHBOARD")
            },
            onBackToTechView = { viewModel.setScreen("S26_DASHBOARD") }
          )
        }

        state.activeScreenId in listOf("S41_EN_ROUTE_MAP", "S42_ARRIVED_CONFIRM", "S43_START_EXECUTION", "S44_EXTRA_WORK_MODAL", "S45_CLIENT_APPROVAL_SIM", "S46_PHOTO_DOCUMENT", "S47_FINISH_JOB", "S48_PAYMENT_COLLECTION", "S50_TAX_INVOICE") -> {
          val order = state.orders.find { it.id == state.currentExecutingOrderId } ?: state.orders.first()
          OrderExecutionScreen(
            order = order,
            sparePartShops = state.sparePartShops,
            onBack = { viewModel.setScreen("S26_DASHBOARD") },
            onStartTrip = { viewModel.startTrip(order.id) },
            onMarkArrived = { viewModel.markArrived(order.id) },
            onStartWork = { viewModel.startWork(order.id) },
            onRequestExtraWork = { title, price, reason, shopName, shopLocation, partBrand ->
              viewModel.requestExtraWork(order.id, title, price, reason, shopName, shopLocation, partBrand)
            },
            onAddPhoto = { isAfter -> viewModel.addWorkPhoto(order.id, isAfter) },
            onCompleteOrder = { viewModel.completeOrder(order.id) },
            onCollectPayment = { method -> viewModel.collectPayment(order.id, method) },
            onOpenChat = {
              viewModel.setTab(1)
              viewModel.setScreen("S53_VIVO_AI_CHAT")
            }
          )
        }

        state.activeScreenId in listOf("S16_PLANS_COMPARE", "S18_CHECKOUT_SIM", "S20_PLAN_SUCCESS") -> {
          PlansScreen(
            state = state,
            onChangePlan = { plan -> viewModel.changePlan(plan) }
          )
        }

        state.activeScreenId in listOf("S53_VIVO_AI_CHAT", "S55_SUPPORT_TICKET") -> {
          ChatAndSupportScreen(
            state = state,
            onSendMessageToCustomer = { msg -> viewModel.addCustomerChatMessage(msg) },
            onAskVivoAi = { prompt -> viewModel.askVivoAi(prompt) }
          )
        }

        state.activeScreenId in listOf("S12_DOCS_UPLOAD", "S14_UNDER_REVIEW", "S08_PROFILE_DATA", "S09_PROF_DECLARATION") -> {
          ProfileAndVerificationScreen(
            state = state,
            onUploadDoc = { docId -> viewModel.simulateUploadDocument(docId) },
            onSubmitVerification = { viewModel.simulateSubmitVerification() },
            onUpdateCoverageRadius = { r -> viewModel.updateCoverageRadius(r) },
            onToggleAutoAccept = { viewModel.toggleAutoAccept() },
            onNavigateToScreen = { id -> viewModel.setScreen(id) }
          )
        }

        state.activeScreenId in listOf("S31_SERVICES_LIST", "S33_ADD_SERVICE") -> {
          ServicesScreen(
            state = state,
            onToggleService = { id -> viewModel.toggleServiceActive(id) },
            onAddNewService = { name, cat, price, dur, desc ->
              viewModel.addNewService(name, cat, price, dur, desc)
            },
            onUpgradePlanClick = { viewModel.setScreen("S16_PLANS_COMPARE") },
            onNavigateToWaqarPurchase = { viewModel.setScreen("S_WAQAR_PURCHASE") }
          )
        }

        else -> {
          when (state.selectedTab) {
            0 -> DashboardScreen(
              state = state,
              onNavigateToOrder = { orderId ->
                viewModel.setScreen("S41_EN_ROUTE_MAP")
              },
              onNavigateToTab = { tab -> viewModel.setTab(tab) },
              onNavigateToScreen = { id -> viewModel.setScreen(id) },
              onStatusChange = { status -> viewModel.setTechnicianStatus(status) }
            )

            1 -> OrdersScreen(
              state = state,
              onSelectOrder = { orderId -> viewModel.setScreen("S41_EN_ROUTE_MAP") },
              onAcceptOrder = { orderId -> viewModel.acceptOrder(orderId) },
              onRejectOrder = { orderId -> viewModel.rejectOrder(orderId) },
              onStartTrip = { orderId ->
                viewModel.startTrip(orderId)
                viewModel.setScreen("S41_EN_ROUTE_MAP")
              },
              onOpenChat = { viewModel.setScreen("S53_VIVO_AI_CHAT") },
              onScheduleFollowUp = { orderId, daysLater ->
                viewModel.scheduleFollowUpMaintenance(orderId, daysLater)
              }
            )

            2 -> ServicesScreen(
              state = state,
              onToggleService = { id -> viewModel.toggleServiceActive(id) },
              onAddNewService = { name, cat, price, dur, desc ->
                viewModel.addNewService(name, cat, price, dur, desc)
              },
              onUpgradePlanClick = { viewModel.setScreen("S16_PLANS_COMPARE") },
              onNavigateToWaqarPurchase = { viewModel.setScreen("S_WAQAR_PURCHASE") }
            )

            3, 4 -> ProfileAndVerificationScreen(
              state = state,
              onUploadDoc = { docId -> viewModel.simulateUploadDocument(docId) },
              onSubmitVerification = { viewModel.simulateSubmitVerification() },
              onUpdateCoverageRadius = { r -> viewModel.updateCoverageRadius(r) },
              onToggleAutoAccept = { viewModel.toggleAutoAccept() },
              onNavigateToScreen = { id -> viewModel.setScreen(id) }
            )
          }
        }
      }

      // Interactive simulation notification banner
      AnimatedVisibility(
        visible = state.bannerNotification != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 10.dp, start = 12.dp, end = 12.dp)
      ) {
        state.bannerNotification?.let { note ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = SallihTealDark,
            shadowElevation = 4.dp,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { viewModel.dismissBanner() }
              .testTag("banner_notification")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = SallihGreenAccent,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = note,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
              )
              IconButton(
                onClick = { viewModel.dismissBanner() },
                modifier = Modifier.size(20.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "إغلاق",
                  tint = Color.White.copy(alpha = 0.7f),
                  modifier = Modifier.size(14.dp)
                )
              }
            }
          }
        }
      }

      // Screen switcher modal sheet (70 screens)
      if (state.showScreenSwitcher) {
        ScreenSwitcherSheet(
          activeScreenId = state.activeScreenId,
          onSelectScreen = { screenId ->
            viewModel.setScreen(screenId)
          },
          onDismiss = { viewModel.toggleScreenSwitcher(false) }
        )
      }
    }
  }
}
