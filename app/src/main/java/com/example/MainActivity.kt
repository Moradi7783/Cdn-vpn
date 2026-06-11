package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.CdnIp
import com.example.ui.CdnVpnViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.CarbonDark
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CdnVpnAppScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CdnVpnAppScreen() {
    val context = LocalContext.current
    val viewModel: CdnVpnViewModel = viewModel()

    val cdnList by viewModel.cdnIpList.collectAsState()
    val selectedCdn by viewModel.selectedCdnIp.collectAsState()
    val isConnected by viewModel.isVpnConnected.collectAsState()
    val isTesting by viewModel.isTestingLatency.collectAsState()

    var showAddSingleDialog by remember { mutableStateOf(false) }
    var showAddBulkDialog by remember { mutableStateOf(false) }

    // Dynamic speed stats simulation
    var downloadSpeed by remember { mutableStateOf("0.0") }
    var uploadSpeed by remember { mutableStateOf("0.0") }

    LaunchedEffect(isConnected) {
        if (isConnected) {
            while (isActive) {
                val d = 12.5 + Math.random() * 45.3
                val u = 3.1 + Math.random() * 14.2
                downloadSpeed = String.format(Locale.US, "%.1f", d)
                uploadSpeed = String.format(Locale.US, "%.1f", u)
                delay(1200)
            }
        } else {
            downloadSpeed = "0.0"
            uploadSpeed = "0.0"
        }
    }

    // Android VPN Permission Launcher
    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnService(context)
            Toast.makeText(context, "اتصال تونل آغاز شد", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "برای مسیریابی صحیح، مجوز سیستم اندروید الزامی است.", Toast.LENGTH_LONG).show()
            viewModel.forceVpnState(false)
        }
    }

    // Wrap in standard RTL layout direction for flawless Persian presentation
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(CyberPrimary, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = "CDN Logo",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "CDN CORE V8.2",
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "پروتکل: HYSTERIA2 / TLS",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CarbonDark
                    ),
                    actions = {
                        IconButton(
                            onClick = { viewModel.testAllLatencies() },
                            enabled = !isTesting,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                    .size(36.dp)
                                    .background(Color(0xFF1E293B), CircleShape)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = CyberPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "پینگ همه",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonDark)
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { showAddSingleDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            shape = RoundedCornerShape(14.dp),
                            border = BoxBorder(1.dp, Color(0xFF334155))
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "تکی", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("افزودن تکی", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { showAddBulkDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "دسته‌ای", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("افزودن دسته‌ای", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CarbonDark)
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Large High Density VPN Activation Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberCard, RoundedCornerShape(24.dp))
                        .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Animated pulsing/rotating cyan halo aura around power button
                        val infiniteTransition = rememberInfiniteTransition(label = "halo")
                        val rotationAngle by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(3500, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "angle"
                        )
                        val haloAlpha by infiniteTransition.animateFloat(
                            initialValue = 0.4f,
                            targetValue = 1.0f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1200, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "alpha"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(110.dp)
                        ) {
                            // Circular running border
                            Canvas(modifier = Modifier.fillMaxSize().rotate(if (isConnected) rotationAngle else 0f)) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        colors = if (isConnected) {
                                            listOf(CyberPrimary, Color(0xFF10B981), CyberPrimary)
                                        } else {
                                            listOf(Color(0xFF374151), Color(0xFF1F2937), Color(0xFF374151))
                                        }
                                    ),
                                    style = Stroke(width = 3.dp.toPx()),
                                    alpha = if (isConnected) haloAlpha else 0.5f
                                )
                            }

                            // Interactive power button
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = if (isConnected) {
                                                listOf(Color(0xFF1E3A8A), Color(0xFF1E293B))
                                            } else {
                                                listOf(Color(0xFF18181B), Color(0xFF09090B))
                                            }
                                        )
                                    )
                                    .clickable {
                                        if (selectedCdn == null) {
                                            Toast.makeText(context, "لطفاً ابتدا یک CDN IP را انتخاب کنید.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val vpnIntent = VpnService.prepare(context)
                                            if (vpnIntent != null) {
                                                vpnConsentLauncher.launch(vpnIntent)
                                            } else {
                                                viewModel.toggleVpn(context)
                                            }
                                        }
                                    }
                                    .border(1.dp, if (isConnected) CyberPrimary else Color(0xFF27272A), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "کلید اتصال",
                                    tint = if (isConnected) CyberPrimary else Color(0xFF71717A),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "وضعیت اتصال",
                                fontSize = 10.sp,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            Text(
                                if (isConnected) "متصل به تونل CDN" else "آماده برای اتصال",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isConnected) Color(0xFF10B981) else Color(0xFFE4E4E7)
                            )
                        }
                    }
                }

                // Grid layout with 2 stats boxes as requested in HTML design
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Box Download
                    val downloadVal = downloadSpeed
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(CyberCard, RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "دریافت",
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "دریافت",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = downloadVal,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mbps",
                                fontSize = 10.sp,
                                color = Color.DarkGray,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }

                    // Box Upload
                    val uploadVal = uploadSpeed
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(CyberCard, RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "ارسال",
                                tint = CyberPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "ارسال",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = uploadVal,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mbps",
                                fontSize = 10.sp,
                                color = Color.DarkGray,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                }

                // Management list header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(CyberCard, RoundedCornerShape(24.dp))
                        .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مدیریت آیپی‌های CDN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )

                        if (cdnList.isNotEmpty()) {
                            Text(
                                text = "پاکسازی همه",
                                color = Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clickable { viewModel.clearAllCdnIps() }
                                    .padding(4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFF1F2937), modifier = Modifier.padding(bottom = 12.dp))

                    if (cdnList.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "لیست خالی است.\nبا استفاده از دکمه‌های زیر، آیپی سالم اضافه کنید.",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(cdnList) { cdn ->
                                CdnIpRowItem(
                                    cdnIp = cdn,
                                    onSelect = { viewModel.selectCdnIp(cdn) },
                                    onDelete = { viewModel.deleteCdnIp(cdn) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add Single Dialog
        if (showAddSingleDialog) {
            var ipInput by remember { mutableStateOf("") }
            var portInput by remember { mutableStateOf("443") }
            var hostInput by remember { mutableStateOf("cloudflare.com") }
            var noteInput by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { showAddSingleDialog = false },
                title = { Text("افزودن دستی CDN IP تکی", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ipInput,
                            onValueChange = { ipInput = it },
                            label = { Text("آدرس IP (مثال: 104.16.85.20)") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it },
                            label = { Text("پورت مقصد") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("هدر هاست / SNI") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text("توضیحات کوتاه (مثال: تهران مپ1)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val parsedPort = portInput.toIntOrNull() ?: 443
                            if (ipInput.trim().isNotEmpty()) {
                                viewModel.addNewCdnIp(
                                    ip = ipInput.trim(),
                                    port = parsedPort,
                                    host = hostInput.trim(),
                                    remarks = noteInput.trim()
                                )
                                showAddSingleDialog = false
                            } else {
                                Toast.makeText(context, "فیلد IP نمی‌تواند خالی باشد", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("ذخیره و ثبت", fontWeight = FontWeight.Bold, color = CyberPrimary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddSingleDialog = false }) {
                        Text("انصراف")
                    }
                },
                containerColor = CyberCard
            )
        }

        // Add Bulk Dialog
        if (showAddBulkDialog) {
            var bulkInput by remember { mutableStateOf("") }
            var portInput by remember { mutableStateOf("443") }
            var hostInput by remember { mutableStateOf("cloudflare.com") }

            AlertDialog(
                onDismissRequest = { showAddBulkDialog = false },
                title = { Text("افزودن دسته‌جمعی CDN IP", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "آی‌پی‌ها را با کاما (,) یا رفتن به خط جدید وارد کنید:",
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )
                        OutlinedTextField(
                            value = bulkInput,
                            onValueChange = { bulkInput = it },
                            placeholder = { Text("104.16.0.1, 151.101.1.6") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it },
                            label = { Text("پورت پیش‌فرض") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("هدر هاست پیش‌فرض") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace)
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val parsedPort = portInput.toIntOrNull() ?: 443
                            if (bulkInput.trim().isNotEmpty()) {
                                viewModel.addBulkCdnIps(
                                    rawIps = bulkInput,
                                    defaultPort = parsedPort,
                                    defaultHost = hostInput.trim()
                                )
                                showAddBulkDialog = false
                            } else {
                                Toast.makeText(context, "مقداری وارد نشده است", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("ذخیره لیست", fontWeight = FontWeight.Bold, color = CyberPrimary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddBulkDialog = false }) {
                        Text("انصراف")
                    }
                },
                containerColor = CyberCard
            )
        }
    }
}

@Composable
fun CdnIpRowItem(
    cdnIp: CdnIp,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .border(
                width = 1.dp,
                color = if (cdnIp.isSelected) CyberPrimary else Color(0xFF1F2937),
                shape = RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = if (cdnIp.isSelected) Color(0xFF1F2433) else CyberCard)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Modern High Density state color line block
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (cdnIp.isSelected) CyberPrimary else Color(0xFF4B5563))
                )

                Spacer(modifier = Modifier.width(2.dp))

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${cdnIp.ip}:${cdnIp.port}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        if (cdnIp.remarks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF1E3A8A), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(cdnIp.remarks, fontSize = 9.sp, color = Color.White)
                            }
                        }
                    }
                    if (cdnIp.hostName.isNotEmpty()) {
                        Text(
                            text = "HOST: ${cdnIp.hostName}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = Color.Gray
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ping latency display badge
                Text(
                    text = if (cdnIp.latency >= 0) "${cdnIp.latency} ms" else "--",
                    fontFamily = FontFamily.Monospace,
                    color = when {
                        cdnIp.latency in 0..150 -> Color(0xFF10B981)
                        cdnIp.latency > 150 -> Color(0xFFF59E0B)
                        else -> Color(0xFF9CA3AF)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف تکی",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BoxBorder(width: androidx.compose.ui.unit.Dp, color: Color) = androidx.compose.foundation.BorderStroke(width, color)
