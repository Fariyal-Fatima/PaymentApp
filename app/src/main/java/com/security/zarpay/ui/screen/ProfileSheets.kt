package com.security.zarpay.ui.screen

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.auth.FirebaseAuth
import com.security.zarpay.repository.LinkedBank
import com.security.zarpay.repository.ProfileRepository
import com.security.zarpay.repository.TrustedDevice
import com.security.zarpay.ui.theme.AppThemeMode
import com.security.zarpay.ui.theme.ThemeManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF0F1B33)
private val Card = Color(0xFF16264A)
private val Muted = Color(0xFF8FA3C4)

private fun prefs(ctx: Context) = ctx.getSharedPreferences("zarpay_prefs", Context.MODE_PRIVATE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(kind: String, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Bg) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            when (kind) {
                "bank" -> BanksSheet()
                "privacy" -> PrivacySheet()
                "devices" -> DevicesSheet()
                "language" -> LanguageSheet()
                "mode" -> ModeSheet()
                "statements" -> StatementSheet()
                "support" -> SupportSheet()
            }
        }
    }
}

@Composable
private fun Title(t: String, sub: String? = null) {
    Text(t, color = Color.White, fontSize = 20.sp)
    if (sub != null) Text(sub, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
    Spacer(Modifier.height(16.dp))
}

private fun uid() = FirebaseAuth.getInstance().currentUser?.uid

// ---------------- Banks ----------------
@Composable
private fun BanksSheet() {
    val repo = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var banks by remember { mutableStateOf<List<LinkedBank>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    val u = uid()

    suspend fun load() { if (u != null) banks = repo.banks(u) }
    LaunchedEffect(u) { load() }

    Title("Linked bank accounts", "Sirf bank ka naam aur last 4 digits save hote hain")
    banks.forEach { b ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp))
                .background(Card).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(b.name, color = Color.White)
                Text("Account ending ${b.last4}", color = Muted, fontSize = 13.sp)
            }
            TextButton(onClick = { scope.launch { u?.let { repo.removeBank(it, b.id); load() } } }) { Text("Remove") }
        }
    }
    if (banks.isEmpty()) Text("Koi bank linked nahi", color = Muted, modifier = Modifier.padding(bottom = 12.dp))

    OutlinedTextField(name, { name = it }, label = { Text("Bank name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        last4, { last4 = it.filter(Char::isDigit).take(4) }, label = { Text("Last 4 digits of account") },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(12.dp))
    Button(
        enabled = name.isNotBlank() && last4.length == 4 && u != null,
        onClick = { scope.launch { repo.addBank(u!!, name.trim(), last4); name = ""; last4 = ""; load() } },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Link bank") }
}

// ---------------- Privacy ----------------
@Composable
private fun PrivacySheet() {
    val repo = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var frozen by remember { mutableStateOf(false) }
    val u = uid()
    LaunchedEffect(u) { if (u != null) frozen = repo.allCardsFrozen(u) }

    Title("Privacy and security")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Freeze all cards", color = Color.White)
            Text("Koi bhi card se payment nahi hoga", color = Muted, fontSize = 13.sp)
        }
        Switch(frozen, { v -> frozen = v; if (u != null) scope.launch { repo.freezeAllCards(u, v) } })
    }
    Spacer(Modifier.height(16.dp))
    Text("Protection status", color = Muted, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    listOf(
        "LLM honeypot" to "Active",
        "Fraud scoring on transfers" to "Active",
        "Request signing (HMAC)" to "Client side",
        "Card number and CVV" to "Never stored"
    ).forEach { (k, v) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(k, color = Color.White); Text(v, color = Color(0xFF3DDC97))
        }
    }
}

// ---------------- Devices ----------------
@Composable
private fun DevicesSheet() {
    val ctx = LocalContext.current
    val repo = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<TrustedDevice>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val u = uid()
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    LaunchedEffect(u) {
        if (u != null) list = repo.registerAndListDevices(u, ctx)
        loading = false
    }

    Title("Trusted devices", "Naye device se login hone par fraud score badhta hai")
    if (loading) Text("Loading...", color = Muted)
    list.forEach { d ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp))
                .background(Card).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(d.name + if (d.isThis) "  (this device)" else "", color = Color.White)
                Text("Last seen ${fmt.format(Date(d.lastSeen))}", color = Muted, fontSize = 13.sp)
            }
            if (!d.isThis) TextButton(onClick = {
                scope.launch { u?.let { repo.removeDevice(it, d.id); list = list.filter { x -> x.id != d.id } } }
            }) { Text("Remove") }
        }
    }
}

// ---------------- Language ----------------
@Composable
private fun LanguageSheet() {
    val ctx = LocalContext.current
    var lang by remember { mutableStateOf(prefs(ctx).getString("lang", "English") ?: "English") }
    Title("Language", "Support assistant isi bhasha mein jawab dega")
    listOf("English", "Hindi").forEach { l ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp))
                .background(if (lang == l) Color(0xFF2457D6) else Card).padding(14.dp)
                .let { it },
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { lang = l; prefs(ctx).edit().putString("lang", l).apply() }, modifier = Modifier.fillMaxWidth()) {
                Text(l, color = Color.White)
            }
        }
    }
    Text("App ke screens abhi English mein hain.", color = Muted, fontSize = 12.sp)
}

// ---------------- Mode ----------------
@Composable
private fun ModeSheet() {
    Title("Mode")
    listOf(
        "Dark" to AppThemeMode.MIDNIGHT_BLUE,
        "Light" to AppThemeMode.CLEAN_WHITE,
        "Hero" to AppThemeMode.MARVEL
    ).forEach { (label, mode) ->
        val sel = ThemeManager.currentTheme == mode
        Button(
            onClick = { ThemeManager.currentTheme = mode },
            colors = ButtonDefaults.buttonColors(containerColor = if (sel) Color(0xFF2457D6) else Card),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) { Text(if (sel) "$label (selected)" else label) }
    }
}

// ---------------- Statements ----------------
@Composable
private fun StatementSheet() {
    val ctx = LocalContext.current
    val repo = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val u = uid()

    Title("Download statements", "Saare sent aur received transactions")
    Button(
        enabled = !busy && u != null,
        onClick = {
            busy = true; msg = null
            scope.launch {
                try {
                    val text = repo.statement(u!!)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
                    }
                    ctx.startActivity(Intent.createChooser(send, "Share statement"))
                } catch (e: Exception) { msg = "Error: ${e.message}" }
                busy = false
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (busy) "Preparing..." else "Generate and share") }
    msg?.let { Text(it, color = Color(0xFFFF6B6B), modifier = Modifier.padding(top = 8.dp)) }
}

// ---------------- Support chat (Gemini) ----------------
@Composable
private fun SupportSheet() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val model = remember {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel("gemini-2.0-flash")
    }
    val lang = prefs(ctx).getString("lang", "English") ?: "English"
    val msgs = remember { mutableStateListOf("Support" to "Namaste, main ZarPay support hoon. Kaise madad karu?") }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Title("Support", "24/7 assistant")
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(msgs) { (who, text) ->
            val me = who == "You"
            Box(Modifier.fillMaxWidth(), contentAlignment = if (me) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(
                    text, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (me) Color(0xFF2457D6) else Card).padding(12.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(input, { input = it }, placeholder = { Text("Type your question") },
            modifier = Modifier.weight(1f), singleLine = true)
        Spacer(Modifier.width(8.dp))
        Button(enabled = !busy && input.isNotBlank(), onClick = {
            val q = input.trim(); input = ""; msgs.add("You" to q); busy = true
            scope.launch {
                val reply = try {
                    model.generateContent(
                        "You are the support assistant of ZarPay, a sandbox payment app. " +
                                "Answer briefly in $lang. Never ask for card numbers, CVV or OTP.\nUser: $q"
                    ).text ?: "Sorry, try again."
                } catch (e: Exception) { "Support abhi available nahi hai. Thodi der baad try karo." }
                msgs.add("Support" to reply); busy = false
            }
        }) { Text("Send") }
    }
}