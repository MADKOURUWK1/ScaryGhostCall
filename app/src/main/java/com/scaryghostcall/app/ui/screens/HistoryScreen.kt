package com.scaryghostcall.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scaryghostcall.app.model.CallHistoryRecord
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.ui.components.SpookyAtmosphereBackground
import com.scaryghostcall.app.ui.theme.AbyssPurple
import com.scaryghostcall.app.ui.theme.BloodCrimson
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.GhostGlowGreen
import com.scaryghostcall.app.ui.theme.SpectralLavender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    records: List<CallHistoryRecord>,
    onBack: () -> Unit,
    onClearHistory: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        SpookyAtmosphereBackground(ghostState = GhostAnimationState.IDLE)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "سجل المكالمات المسكونة",
                        color = EctoplasmCyan,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (records.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "مسح السجل",
                            tint = BloodCrimson
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (records.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لسه ما اتصلتش بالعفريت زغلول!\nارجع واضغط CALL GHOST",
                        color = SpectralLavender,
                        fontSize = 15.sp
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(records, key = { it.id }) { rec ->
                        HistoryCard(record = rec)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(record: CallHistoryRecord) {
    val formatter = SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale("ar", "EG"))
    val dateLabel = formatter.format(Date(record.startedAtMs))
    val mins = record.durationSeconds / 60
    val secs = record.durationSeconds % 60

    Surface(
        color = AbyssPurple.copy(alpha = 0.8f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SpectralLavender.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = dateLabel, color = EctoplasmCyan, fontSize = 12.sp)
                Text(
                    text = "المدة: %02d:%02d".format(mins, secs),
                    color = GhostGlowGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            record.messages.take(6).forEach { msg ->
                Text(
                    text = if (msg.isGhost) "👻 ${msg.text}" else "🧑 ${msg.text}",
                    color = if (msg.isGhost) Color.White else SpectralLavender,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            if (record.messages.size > 6) {
                Text(
                    text = "... +${record.messages.size - 6} رسائل أخرى",
                    color = SpectralLavender.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
