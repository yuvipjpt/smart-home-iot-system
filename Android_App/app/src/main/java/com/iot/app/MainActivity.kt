package com.iot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import com.iot.app.model.*
import com.iot.app.network.DiscoveryService
import com.iot.app.network.DiscoveryResponse
import com.iot.app.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppState {
    DISCOVERING,
    DEVICE_SELECTION,
    SETUP,
    DASHBOARD
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val darkTheme = isSystemInDarkTheme()
            val colors = if (darkTheme) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    var appState by remember { mutableStateOf(AppState.DISCOVERING) }
    var targetIp by remember { mutableStateOf("192.168.4.1") }
    var discoveryError by remember { mutableStateOf<String?>(null) }
    var discoveredDevices by remember { mutableStateOf<List<DiscoveryResponse>>(emptyList()) }
    
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            // Try UDP Discovery
            val devices = DiscoveryService.discoverDevices()
            if (devices.isNotEmpty()) {
                discoveredDevices = devices
                if (devices.size == 1) {
                    val device = devices.first()
                    targetIp = device.ip
                    if (device.mode == "AP") {
                        appState = AppState.SETUP
                    } else {
                        appState = AppState.DASHBOARD
                    }
                } else {
                    appState = AppState.DEVICE_SELECTION
                }
            } else {
                // Fallback
                try {
                    RetrofitClient.getInstance("http://192.168.4.1/")
                    val response = withContext(Dispatchers.IO) {
                        RetrofitClient.apiService.getStatus()
                    }
                    if (response.isSuccessful) {
                        targetIp = "192.168.4.1"
                        appState = AppState.SETUP
                    } else {
                        discoveryError = "No devices found. Please connect to ESP8266_Config."
                    }
                } catch (e: Exception) {
                    discoveryError = "No devices found. Please connect to ESP8266_Config or ensure you are on the same Wi-Fi network."
                }
            }
        }
    }

    when (appState) {
        AppState.DISCOVERING -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (discoveryError == null) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Looking for device...")
                    } else {
                        Text(discoveryError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                        Button(onClick = { 
                            discoveryError = null
                            appState = AppState.DISCOVERING
                        }) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
        AppState.DEVICE_SELECTION -> {
            DeviceSelectionScreen(discoveredDevices) { selectedDevice ->
                targetIp = selectedDevice.ip
                if (selectedDevice.mode == "AP") {
                    appState = AppState.SETUP
                } else {
                    appState = AppState.DASHBOARD
                }
            }
        }
        AppState.SETUP -> {
            SetupScreen(targetIp)
        }
        AppState.DASHBOARD -> {
            DashboardScreen(targetIp, onBack = if (discoveredDevices.size > 1) { { appState = AppState.DEVICE_SELECTION } } else null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSelectionScreen(devices: List<DiscoveryResponse>, onSelect: (DiscoveryResponse) -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Select Room / Device") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            items(devices) { device ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clickable { onSelect(device) },
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = device.device_name, style = MaterialTheme.typography.titleLarge)
                        Text(text = "IP: ${device.ip}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(targetIp: String) {
    var deviceName by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRebooting by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Device Setup") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isRebooting) {
                Text(
                    "Device is connecting to Wi-Fi...\nPlease connect your phone to the same Wi-Fi and restart the app.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text("Enter your home Wi-Fi details:", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Device / Room Name (e.g. Living Room)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("Wi-Fi Name (SSID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Wi-Fi Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = {
                        isRebooting = true
                        coroutineScope.launch {
                            try {
                                RetrofitClient.getInstance("http://$targetIp/")
                                val req = ConnectRequest(deviceName.ifBlank { null }, ssid, password)
                                withContext(Dispatchers.IO) {
                                    RetrofitClient.apiService.connectToWifi(req)
                                }
                            } catch (e: Exception) {
                                // Connection drop expected during reboot
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Connect ESP to Wi-Fi")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(targetIp: String, onBack: (() -> Unit)? = null) {
    var status by remember { mutableStateOf<SystemStatus?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf<Relay?>(null) }
    var editName by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    fun fetchStatus(showLoading: Boolean = true) {
        coroutineScope.launch {
            if (showLoading) isLoading = true
            if (showLoading) errorMsg = null
            try {
                RetrofitClient.getInstance("http://$targetIp/")
                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.apiService.getStatus()
                }
                if (response.isSuccessful) {
                    status = response.body()
                } else {
                    if (showLoading) errorMsg = "Error: ${response.code()}"
                }
            } catch (e: Exception) {
                if (showLoading) errorMsg = e.localizedMessage
            } finally {
                if (showLoading) isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        fetchStatus(showLoading = true)
        while (true) {
            kotlinx.coroutines.delay(2000)
            fetchStatus(showLoading = false)
        }
    }

    if (showEditDialog != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = null },
            title = { Text("Edit Relay Name") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("Relay Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val relay = showEditDialog!!
                    showEditDialog = null
                    coroutineScope.launch {
                        try {
                            val req = ConfigRequest(relays = listOf(RelayConfigItem(relay.id, editName)))
                            withContext(Dispatchers.IO) {
                                RetrofitClient.apiService.updateConfig(req)
                            }
                            fetchStatus()
                        } catch (e: Exception) {
                            errorMsg = "Failed to update name: ${e.message}"
                        }
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = null }) { Text("Cancel") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Factory Reset") },
            text = { Text("Are you sure you want to reset the ESP to its default settings? This will erase saved Wi-Fi credentials and it will reboot into Setup mode.") },
            confirmButton = {
                Button(onClick = {
                    showResetDialog = false
                    isResetting = true
                    coroutineScope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                RetrofitClient.apiService.resetDevice()
                            }
                        } catch (e: Exception) {
                            // Reboot drops connection
                        }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(status?.deviceName ?: "IoT Controller") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    Button(onClick = { fetchStatus(showLoading = true) }) {
                        Text("Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            if (isResetting) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Device is resetting...\nPlease connect your phone to the ESP8266_Config network and restart the app.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            } else if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else if (errorMsg != null) {
                Text(text = errorMsg ?: "", color = MaterialTheme.colorScheme.error)
            } else if (status != null) {
                Text(text = "IP Address: $targetIp", style = MaterialTheme.typography.bodyMedium)
                Text(text = "Mode: ${status?.mode}", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(16.dp))
                
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(status!!.relays) { relay ->
                        RelayItem(
                            relay = relay,
                            onToggle = { newState ->
                                coroutineScope.launch {
                                    try {
                                        val req = RelayRequest(relay.id, newState)
                                        val res = withContext(Dispatchers.IO) {
                                            RetrofitClient.apiService.toggleRelay(req)
                                        }
                                        if (res.isSuccessful) {
                                            fetchStatus(showLoading = false)
                                        }
                                    } catch (e: Exception) {
                                        if (errorMsg == null) errorMsg = "Toggle failed: ${e.message}"
                                    }
                                }
                            },
                            onEditClick = {
                                editName = relay.name
                                showEditDialog = relay
                            }
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Factory Reset Device")
                }
            }
        }
    }
}

@Composable
fun RelayItem(relay: Relay, onToggle: (Boolean) -> Unit, onEditClick: () -> Unit) {
    var localState by remember(relay.state) { mutableStateOf(relay.state) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable { onEditClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = relay.name, style = MaterialTheme.typography.titleLarge)
                Text(text = if (localState) "ON" else "OFF", color = MaterialTheme.colorScheme.primary)
                Text(text = "Tap to edit name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = localState,
                onCheckedChange = { newState ->
                    localState = newState
                    onToggle(newState)
                }
            )
        }
    }
}
