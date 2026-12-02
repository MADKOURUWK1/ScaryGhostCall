package com.scaryghostcall.app.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scaryghostcall.app.model.GhostCallUiState
import com.scaryghostcall.app.ui.theme.AbyssPurple
import com.scaryghostcall.app.ui.theme.CryptPurple
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.GhostGlowGreen
import com.scaryghostcall.app.ui.theme.SpectralLavender
import com.scaryghostcall.app.ui.theme.VoidBlack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineInfoBottomSheet(
    uiState: GhostCallUiState,
    onImportModelUri: (android.net.Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportModelUri(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AbyssPurple
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "محرك الذكاء والصوت (100% أوفلاين ومجاني)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = EctoplasmCyan
            )

            InfoBlock(
                title = "1. العقل المحلي (AI Brain)",
                body = "${uiState.activeBrainMode.displayLabel}\n${uiState.modelStatusMessage}\n\n" +
                    "• لا توجد أي مفاتيح API أو خوادم خارجية أو إنترنت.\n" +
                    "• لتشغيل نموذج لغوي محلي حقيقي على جهازك (مثل Gemma أو Qwen بصيغة .litertlm)، يمكنك اختيار ملف .litertlm من ذاكرة الهاتف."
            )

            Button(
                onClick = { modelPicker.launch(arrayOf("*/*")) },
                enabled = !uiState.isModelLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EctoplasmCyan,
                    contentColor = VoidBlack
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (uiState.isModelLoading) {
                        "جاري تحميل النموذج المحلي..."
                    } else {
                        "اختيار نموذج محلي (.litertlm)"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            InfoBlock(
                title = "2. الصوت المصري (TTS & STT)",
                body = "• النطق: ${uiState.ttsInfo.note}\n• الاستماع: ${uiState.sttInfo.note}"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إعدادات الصوت TTS", color = SpectralLavender, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إغلاق", color = GhostGlowGreen, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InfoBlock(title: String, body: String) {
    Surface(
        color = CryptPurple,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, fontWeight = FontWeight.Bold, color = GhostGlowGreen, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = body, color = SpectralLavender, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
