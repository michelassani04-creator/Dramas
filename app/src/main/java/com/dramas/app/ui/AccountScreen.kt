package com.dramas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dramas.app.data.AppState
import kotlinx.coroutines.launch

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, password: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(label, color = DW.Text2, fontSize = 13.sp)
        Box(
            Modifier.padding(top = 4.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp))
                .background(DW.Raised).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun AccountScreen(state: AppState, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val toast = rememberToast()
    var mode by remember { mutableIntStateOf(0) } // 0 = créer un compte, 1 = se connecter
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(DW.Bg)) {
        ScreenBar("Compte", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            if (state.email.isNotEmpty()) {
                Card {
                    Text("Connecté", color = DW.Text2, fontSize = 13.sp)
                    Text(state.email, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("ID ${state.userId}", color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    Text(
                        "Vos jetons, points et votre VIP sont enregistrés sur ce compte.",
                        color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { scope.launch { state.logout(); toast("Déconnecté") } },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text("Se déconnecter", color = Color.White) }
            } else {
                Card {
                    Text("Compte invité", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Créez un compte pour retrouver vos jetons et votre VIP après une réinstallation ou sur un autre téléphone. " +
                            "Sans compte, ils sont perdus si vous changez de téléphone.",
                        color = DW.Text2, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("Créer un compte", mode == 0) { mode = 0 }
                    Chip("Se connecter", mode == 1) { mode = 1 }
                }
                Field("E-mail", email, { email = it })
                Field("Mot de passe (6 caractères minimum)", pw, { pw = it }, password = true)
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        scope.launch {
                            val err = if (mode == 0) state.register(email, pw) else state.login(email, pw)
                            busy = false
                            if (err == null) { toast(if (mode == 0) "Compte créé" else "Connecté"); pw = "" } else toast(err)
                        }
                    },
                    enabled = !busy && email.isNotBlank() && pw.length >= 6,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary, disabledContainerColor = DW.Raised),
                    modifier = Modifier.padding(top = 20.dp).fillMaxWidth().height(50.dp),
                ) { Text(if (mode == 0) "Créer mon compte" else "Se connecter", fontWeight = FontWeight.Bold) }
                Text(
                    "La récupération du mot de passe n'est pas encore disponible : conservez-le précieusement.",
                    color = DW.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
