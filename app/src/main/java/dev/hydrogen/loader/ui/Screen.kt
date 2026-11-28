package dev.hydrogen.loader.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hydrogen.loader.AppItem
import dev.hydrogen.loader.MainViewModel
import dev.hydrogen.loader.Prefs
import dev.hydrogen.loader.R
import dev.hydrogen.loader.ShizukuBridge

@Composable
fun HydrogenApp(vm: MainViewModel, onShizukuAction: () -> Unit, onOverlay: () -> Unit) {
    val shizuku by vm.shizuku.collectAsState()
    val floating by vm.floating.collectAsState()

    Box(
        Modifier
            .fillMaxSize()
            .background(HBg)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(HPurple.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(0f, 0f), radius = size.width * 1.1f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(HGreen.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width, size.height * 0.55f), radius = size.width * 1.0f
                    )
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Header()

            // ---------- setup ----------
            HCardBox("Setup") {
                val (sText, sOk, sBtn) = when (shizuku) {
                    ShizukuBridge.State.NOT_RUNNING -> Triple("Not running", false, "Open Shizuku")
                    ShizukuBridge.State.NO_PERMISSION -> Triple("Needs permission", false, "Grant")
                    ShizukuBridge.State.READY -> Triple("Connected", true, "")
                }
                StatusRow("Shizuku", "shell access for patching + F1", sText, sOk, sBtn, onShizukuAction)
                Spacer(Modifier.height(10.dp))
                StatusRow(
                    "Overlay", "draw the floating button over apps",
                    if (vm.overlayGranted) "Allowed" else "Not allowed", vm.overlayGranted,
                    if (vm.overlayGranted) "" else "Allow", onOverlay
                )
            }

            // ---------- patch ----------
            HCardBox("Play Store patch") {
                Text(
                    "Sets the target app's installer to com.android.vending so it thinks it came from Google Play.",
                    color = HDim, fontSize = 12.sp, lineHeight = 17.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = vm.query,
                    onValueChange = { vm.query = it },
                    singleLine = true,
                    placeholder = { Text("Search apps", color = HDim) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = HDim) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HGreen,
                        unfocusedBorderColor = Color(0xFF2A2A3D),
                        focusedTextColor = HText,
                        unfocusedTextColor = HText,
                        cursorColor = HGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F0F19))
                ) {
                    val list = vm.filtered()
                    if (list.isEmpty()) {
                        Text("no apps", color = HDim, modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(6.dp)) {
                            items(list, key = { it.pkg }) { a ->
                                AppRow(a, a.pkg == vm.selected, a.pkg in vm.patched) { vm.selected = a.pkg }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val sel = vm.selected
                GradientButton(
                    text = if (vm.busy) "Working…" else if (sel == null) "Pick an app" else "Patch  $sel",
                    enabled = sel != null && !vm.busy && shizuku == ShizukuBridge.State.READY,
                    modifier = Modifier.fillMaxWidth()
                ) { sel?.let { vm.patch(it) } }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("Re-apply all (${vm.patched.size})", vm.patched.isNotEmpty() && !vm.busy, Modifier.weight(1f)) { vm.repatchAll() }
                    GhostButton("Revert selected", sel != null && sel in vm.patched && !vm.busy, Modifier.weight(1f)) { sel?.let { vm.revert(it) } }
                }
            }

            // ---------- floating button ----------
            HCardBox("F1 floating button") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .alpha(vm.opacity),
                        contentAlignment = Alignment.Center
                    ) {
                        val s = (vm.size * 0.9f).coerceAtMost(64f).dp
                        Box(
                            Modifier
                                .size(s)
                                .clip(RoundedCornerShape(s * 0.28f))
                                .background(HGradientDiag)
                                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(s * 0.28f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painterResource(R.drawable.logo_white), null,
                                modifier = Modifier.size(s * 0.58f),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Tap = F1, drag = move", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("snaps to the nearest screen edge", color = HDim, fontSize = 12.sp)
                    }
                    Switch(
                        checked = floating,
                        onCheckedChange = { vm.toggleFloating() },
                        enabled = vm.overlayGranted,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = HGreen,
                            checkedThumbColor = Color.Black
                        )
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Size  ${vm.size}dp", color = HDim, fontSize = 12.sp)
                Slider(
                    value = vm.size.toFloat(), onValueChange = { vm.size = it.toInt() },
                    onValueChangeFinished = { vm.applyFloatingPrefs(true) },
                    valueRange = 40f..100f,
                    colors = SliderDefaults.colors(thumbColor = HGreen, activeTrackColor = HPurple)
                )
                Text("Opacity  ${(vm.opacity * 100).toInt()}%", color = HDim, fontSize = 12.sp)
                Slider(
                    value = vm.opacity, onValueChange = { vm.opacity = it },
                    onValueChangeFinished = { vm.applyFloatingPrefs(true) },
                    valueRange = 0.3f..1f,
                    colors = SliderDefaults.colors(thumbColor = HGreen, activeTrackColor = HPurple)
                )
            }

            // ---------- log ----------
            HCardBox("Log") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF07070C))
                        .verticalScroll(rememberScrollState(), reverseScrolling = true)
                        .padding(10.dp)
                ) {
                    vm.log.forEach {
                        Text(
                            it,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (it.startsWith("✗")) Color(0xFFFF6B6B) else if (it.startsWith("✓")) HGreen else HDim
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Image(painterResource(R.drawable.logo_color), "logo", Modifier.height(52.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Hydrogen Loader", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .width(120.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HGradient)
            )
        }
    }
}

@Composable
private fun HCardBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(HCard.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Text(title.uppercase(), fontSize = 11.sp, letterSpacing = 1.6.sp, color = HDim, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun StatusRow(title: String, sub: String, status: String, ok: Boolean, btn: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HCardHi)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
            tint = if (ok) HGreen else Color(0xFFFFB84D), modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text("$status · $sub", color = HDim, fontSize = 11.sp, lineHeight = 14.sp)
        }
        if (btn.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            GradientButton(btn, true, Modifier, compact = true, onClick = onClick)
        }
    }
}

@Composable
private fun AppRow(a: AppItem, selected: Boolean, patched: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .then(if (selected) Modifier.border(1.5.dp, HGradient, shape) else Modifier)
            .background(if (selected) HCardHi else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (a.icon != null) Image(a.icon, null, Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
        else Box(Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(HCardHi))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(a.label, maxLines = 1, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(a.pkg, maxLines = 1, color = HDim, fontSize = 10.sp)
        }
        val isPlay = a.installer == Prefs.PLAY_STORE
        val (txt, col) = when {
            isPlay && patched -> "patched" to HGreen
            isPlay -> "play store" to HGreen
            a.installer == null -> "sideloaded" to Color(0xFFFFB84D)
            else -> a.installer.substringAfterLast('.') to HDim
        }
        Text(txt, color = col, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun GradientButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 16.dp)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .background(HGradient)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 8.dp else 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 14.sp, maxLines = 1)
    }
}

@Composable
private fun GhostButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
