package com.litex.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ui.theme.*

@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().background(DeepBlack).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text("LiteX Pro", style = MaterialTheme.typography.displaySmall, color = PureWhite)
        Spacer(Modifier.height(10.dp))
        Text("Fast. Smart. Powerful.", color = NeonCyan, fontSize = 18.sp)
        Spacer(Modifier.height(30.dp))
        Feature(Icons.Default.Speed, "Fast browsing", "Optimized navigation and data-saving controls.")
        Feature(Icons.Default.Security, "Privacy first", "Secure WebView settings and private tabs.")
        Feature(Icons.Default.AutoAwesome, "AI ready", "Summarize and ask questions about web pages.")
        Spacer(Modifier.height(24.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Get Started") }
        Spacer(Modifier.weight(1f))
    }
}

@Composable private fun Feature(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = NeonCyan, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(16.dp))
        Column { Text(title, color = PureWhite, style = MaterialTheme.typography.titleMedium); Text(body, color = SoftGray, style = MaterialTheme.typography.bodyMedium) }
    }
}
