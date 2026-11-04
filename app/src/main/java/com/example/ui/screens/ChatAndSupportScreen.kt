package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChatMessage
import com.example.ui.SulhUiState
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

@Composable
fun ChatAndSupportScreen(
  state: SulhUiState,
  onSendMessageToCustomer: (String) -> Unit,
  onAskVivoAi: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedTab by remember { mutableStateOf(0) }
  val tabs = listOf("محادثة العميل", "المساعد فيفو", "تذكرة الدعم #S2048")

  var inputText by remember { mutableStateOf("") }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = SallihSurface,
      contentColor = SallihTealPrimary
    ) {
      tabs.forEachIndexed { index, title ->
        Tab(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          text = {
            Text(
              text = title,
              fontSize = 11.5.sp,
              fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
              color = if (selectedTab == index) SallihTealPrimary else SallihSlate500
            )
          },
          modifier = Modifier.testTag("chat_tab_$index")
        )
      }
    }

    when (selectedTab) {
      0 -> {
        // Customer Chat with Quick Reply Chips
        val quickChips = listOf(
          "أنا في الطريق، 10 دقائق وأصل",
          "وصلت عند الباب، يرجى الفتح",
          "تم فحص المشكلة وبدء الإصلاح",
          "أحتاج قطعة إضافية للمعاينة",
          "انتهيت من العمل ولله الحمد"
        )

        Column(modifier = Modifier.fillMaxSize()) {
          // Quick Chips Row
          LazyRow(
            modifier = Modifier
              .fillMaxWidth()
              .background(SallihSurface)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(quickChips) { chip ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = SallihTealLight,
                modifier = Modifier
                  .clickable { onSendMessageToCustomer(chip) }
                  .testTag("quick_chip_${chip.take(5)}")
              ) {
                Text(
                  text = chip,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Medium,
                  color = SallihTealDark,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }

          Divider(color = SallihSlate200, thickness = 0.5.dp)

          // Messages List
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(state.customerChatMessages) { msg ->
              ChatBubble(msg)
            }
          }

          // Input field
          Surface(
            color = SallihSurface,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("اكتب رسالتك للعميل (سيتم الرد بمحاكاة فورية)...", fontSize = 11.sp, color = SallihSlate400) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("chat_input_field"),
                shape = RoundedCornerShape(20.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              IconButton(
                onClick = {
                  if (inputText.isNotBlank()) {
                    onSendMessageToCustomer(inputText)
                    inputText = ""
                  }
                },
                modifier = Modifier.testTag("send_chat_msg_btn")
              ) {
                Icon(imageVector = Icons.Default.Send, contentDescription = "إرسال", tint = SallihTealPrimary)
              }
            }
          }
        }
      }

      1 -> {
        // Vivo AI Assistant Screen
        val vivoPromptChips = listOf(
          "كيف أحسب تسعير تركيب مكيف سبليت؟",
          "صيغة خطاب مقترح للعميل لطلب عمل إضافي",
          "نصائح لرفع تقييمي إلى 5 نجوم",
          "ملخص أرباحي وخطة الوصول لـ 5000 ر.س"
        )

        Column(modifier = Modifier.fillMaxSize()) {
          LazyRow(
            modifier = Modifier
              .fillMaxWidth()
              .background(SallihSurface)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(vivoPromptChips) { chip ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = SallihTealLight,
                modifier = Modifier
                  .clickable { onAskVivoAi(chip) }
                  .testTag("vivo_chip_${chip.take(5)}")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(11.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(text = chip, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = SallihTealDark)
                }
              }
            }
          }

          Divider(color = SallihSlate200, thickness = 0.5.dp)

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(state.vivoChatMessages) { msg ->
              ChatBubble(msg, isAi = !msg.isFromMe)
            }
          }

          Surface(
            color = SallihSurface,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("اسأل فيفو عن التسعير أو النصائح المهنية...", fontSize = 11.sp, color = SallihSlate400) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("vivo_input_field"),
                shape = RoundedCornerShape(20.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              IconButton(
                onClick = {
                  if (inputText.isNotBlank()) {
                    onAskVivoAi(inputText)
                    inputText = ""
                  }
                },
                modifier = Modifier.testTag("send_vivo_msg_btn")
              ) {
                Icon(imageVector = Icons.Default.Send, contentDescription = "إرسال", tint = SallihTealPrimary)
              }
            }
          }
        }
      }

      2 -> {
        // Support Ticket #S2048 Screen
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          item {
            Card(
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = SallihSurface),
              border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
              elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "تذكرة الدعم ${state.supportTicket.id}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihSlate900
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SallihAmberLight
                  ) {
                    Text(
                      text = state.supportTicket.statusAr,
                      fontSize = 9.5.sp,
                      color = SallihAmberWarning,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = state.supportTicket.subject,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = SallihSlate900
                )
                Text(
                  text = "تاريخ التذكرة: ${state.supportTicket.date}",
                  fontSize = 10.sp,
                  color = SallihSlate500
                )
              }
            }
          }

          items(state.supportTicket.messages) { msg ->
            ChatBubble(msg)
          }

          item {
            Card(
              shape = RoundedCornerShape(10.dp),
              colors = CardDefaults.cardColors(containerColor = SallihTealLight),
              border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(imageVector = Icons.Default.HeadsetMic, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "فريق دعم صلح متواجد لخدمتكم 24/7 لضمان حقوق الفني والعميل.",
                  fontSize = 10.5.sp,
                  color = SallihTealDark
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ChatBubble(msg: ChatMessage, isAi: Boolean = false) {
  if (msg.isSystemAlert) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 4.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = SallihSlate100
      ) {
        Text(
          text = msg.messageText,
          fontSize = 10.sp,
          color = SallihSlate500,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
      }
    }
    return
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (msg.isFromMe) Arrangement.End else Arrangement.Start
  ) {
    Surface(
      shape = RoundedCornerShape(
        topStart = 12.dp,
        topEnd = 12.dp,
        bottomStart = if (msg.isFromMe) 12.dp else 2.dp,
        bottomEnd = if (msg.isFromMe) 2.dp else 12.dp
      ),
      color = when {
        msg.isFromMe -> SallihTealPrimary
        isAi -> SallihBlueSecondary
        else -> SallihSurface
      },
      border = if (!msg.isFromMe && !isAi) androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200) else null,
      shadowElevation = 0.5.dp,
      modifier = Modifier.widthIn(max = 280.dp)
    ) {
      Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
        if (!msg.isFromMe) {
          Text(
            text = msg.senderName,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isAi) Color.White.copy(alpha = 0.9f) else SallihTealDark
          )
          Spacer(modifier = Modifier.height(2.dp))
        }

        Text(
          text = msg.messageText,
          fontSize = 11.5.sp,
          color = if (msg.isFromMe || isAi) Color.White else SallihSlate900,
          lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = msg.timeString,
          fontSize = 8.5.sp,
          color = if (msg.isFromMe || isAi) Color.White.copy(alpha = 0.7f) else SallihSlate400,
          modifier = Modifier.align(Alignment.End)
        )
      }
    }
  }
}
