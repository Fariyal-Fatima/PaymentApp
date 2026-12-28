package com.security.zarpay.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.security.zarpay.repository.CardRepository
import com.security.zarpay.security.CardValidator
import kotlinx.coroutines.launch

@Composable
fun CardSetupScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val repo = remember { CardRepository() }

    var number by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var cvv by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("5000") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val digits = number.filter { it.isDigit() }
    val brand = CardValidator.brand(number)

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0A1628)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add your card", color = Color.White, fontSize = 24.sp)
        Text("Sandbox mode: sirf test cards use karo", color = Color.Gray)

        Box(
            Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7F00FF), Color(0xFFE100FF))))
                .padding(20.dp)
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(brand, color = Color.White)
                Text(
                    digits.chunked(4).joinToString("  ").ifEmpty { "••••  ••••  ••••  ••••" },
                    color = Color.White, fontSize = 20.sp, fontFamily = FontFamily.Monospace
                )
                Text("EXP ${expiry.ifEmpty { "MM/YY" }}  •  ₹${balance.ifEmpty { "0" }}", color = Color.White)
            }
        }

        OutlinedTextField(
            value = number,
            onValueChange = { if (it.filter { c -> c.isDigit() }.length <= 19) number = it },
            label = { Text("Card number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = expiry, onValueChange = { if (it.length <= 5) expiry = it },
                label = { Text("MM/YY") }, modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = cvv, onValueChange = { if (it.length <= 4) cvv = it },
                label = { Text("CVV") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = balance, onValueChange = { balance = it.filter { c -> c.isDigit() }.take(6) },
            label = { Text("Opening balance ₹ (demo wallet)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        error?.let { Text(it, color = Color(0xFFFF6B6B)) }

        Button(
            enabled = !saving,
            onClick = {
                val bal = balance.toDoubleOrNull() ?: 0.0
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                error = when {
                    uid == null -> "Login nahi hai, dobara login karo"
                    !CardValidator.isValidNumber(number) -> "Card number invalid hai"
                    !CardValidator.isValidExpiry(expiry) -> "Expiry invalid ya nikal chuki hai"
                    !CardValidator.isValidCvv(cvv) -> "CVV invalid hai"
                    bal <= 0 -> "Balance 0 se zyada rakho"
                    else -> null
                }
                if (error == null && uid != null) {
                    val last4 = digits.takeLast(4)
                    val exp = expiry
                    number = ""; cvv = ""   // sensitive data turant hatao
                    saving = true
                    scope.launch {
                        repo.addCard(uid, last4, brand, exp, bal).fold(
                            onSuccess = { onDone() },
                            onFailure = { error = "Save fail: ${it.message}"; saving = false }
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (saving) "Saving..." else "Save card securely") }

        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
    }
}