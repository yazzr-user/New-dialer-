package com.sonic.dialer2

import android.os.Bundle
import android.provider.CallLog
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.data.CallLogRepository
import com.sonic.dialer2.data.ContactsRepository
import com.sonic.dialer2.data.DeviceCallLogEntry
import com.sonic.dialer2.data.DeviceContact
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.CallRouteResult
import com.sonic.dialer2.telecom.DialerRoleManager
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.ui.editor.CustomiseCentreScreen
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.Dialer2Theme
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as DialerApplication
        val contactsRepo = ContactsRepository(this)
        val callLogRepo = CallLogRepository(this)

        setContent {
            val config by app.layoutStorage.config.collectAsState()
            val policy by app.simRouter.policy.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            var selectedTab by remember { mutableIntStateOf(0) }
            var dialed by remember { mutableStateOf("") }
            var contacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
            var recents by remember { mutableStateOf<List<DeviceCallLogEntry>>(emptyList()) }
            var pendingSelection by remember { mutableStateOf<CallRouteResult.NeedsSelection?>(null) }
            var isDefaultDialer by remember { mutableStateOf(DialerRoleManager.isDefaultDialer(this)) }

            val roleLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) {
                isDefaultDialer = DialerRoleManager.isDefaultDialer(this)
            }

            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                scope.launch {
                    contacts = contactsRepo.loadContacts()
                    recents = callLogRepo.loadRecentCalls()
                }
            }

            LaunchedEffect(Unit) {
                val missing = DialerRoleManager.missingPermissions(this@MainActivity)
                if (missing.isNotEmpty()) {
                    permLauncher.launch(missing.toTypedArray())
                } else {
                    contacts = contactsRepo.loadContacts()
                    recents = callLogRepo.loadRecentCalls()
                }
            }

            fun initiateCall(number: String, entryPoint: CallEntryPoint, incomingSlot: Int? = null) {
                when (val result = app.simRouter.placeCall(number, entryPoint, incomingSimSlotIgnored = incomingSlot)) {
                    is CallRouteResult.Routed -> {
                        scope.launch { snackbarHostState.showSnackbar("Calling $number via ${result.simLabel}") }
                    }
                    is CallRouteResult.NeedsSelection -> pendingSelection = result
                    is CallRouteResult.BlockedUnavailable -> {
                        scope.launch { snackbarHostState.showSnackbar(result.message) }
                    }
                }
            }

            Dialer2Theme(darkTheme = config.darkTheme) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = Color(0xFF03050A),
                    bottomBar = {
                        NavigationBar(containerColor = Color(0xE60B1018)) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Filled.Dialpad, null) },
                                label = { Text("Dialer") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Filled.History, null) },
                                label = { Text("Recents") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Filled.Contacts, null) },
                                label = { Text("Contacts") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Filled.Tune, null) },
                                label = { Text("Customise") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 4,
                                onClick = { selectedTab = 4 },
                                icon = { Icon(Icons.Filled.SimCard, null) },
                                label = { Text("SIM") }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            0 -> {
                                val dialpadScreen = config.screens[ScreenType.DIALPAD] ?: return@Box
                                SharedLayoutRenderer(
                                    screen = dialpadScreen,
                                    timeSec = dialpadScreen.durationSec,
                                    darkTheme = config.darkTheme,
                                    lowPerformanceMode = config.lowPerformanceMode,
                                    dialedNumber = dialed,
                                    onDialKey = { d -> if (dialed.length < 18) dialed += d },
                                    onDeleteDigit = { if (dialed.isNotEmpty()) dialed = dialed.dropLast(1) },
                                    onElementAction = { id ->
                                        if (id == "call_btn" && dialed.isNotBlank()) {
                                            initiateCall(dialed, CallEntryPoint.DIALPAD)
                                        }
                                    }
                                )
                            }
                            1 -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(recents) { entry ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlassSurface(18.dp, config.darkTheme, config.lowPerformanceMode)
                                                .clickable {
                                                    val ep = if (entry.type == CallLog.Calls.MISSED_TYPE) {
                                                        CallEntryPoint.MISSED_CALLBACK
                                                    } else {
                                                        CallEntryPoint.RECENTS
                                                    }
                                                    initiateCall(entry.number, ep)
                                                }
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    entry.name,
                                                    color = if (entry.type == CallLog.Calls.MISSED_TYPE) Color(0xFFF87171) else Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(entry.number, color = Color.LightGray, fontSize = 12.sp)
                                            }
                                            Icon(Icons.Filled.Call, contentDescription = "Call back", tint = Color(0xFF4ADE80))
                                        }
                                    }
                                }
                            }
                            2 -> {
                                var search by remember { mutableStateOf("") }
                                val filtered = contacts.filter {
                                    search.isBlank() || it.name.contains(search, true) || it.number.contains(search)
                                }
                                Column(Modifier.fillMaxSize().padding(14.dp)) {
                                    OutlinedTextField(
                                        value = search,
                                        onValueChange = { search = it },
                                        label = { Text("Search contacts") },
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                    )
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(filtered) { c ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .liquidGlassSurface(18.dp, config.darkTheme, config.lowPerformanceMode)
                                                    .clickable { initiateCall(c.number, CallEntryPoint.CONTACTS) }
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(c.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                    Text(c.number, color = Color.LightGray, fontSize = 12.sp)
                                                }
                                                Icon(Icons.Filled.Call, contentDescription = "Call", tint = Color(0xFF4ADE80))
                                            }
                                        }
                                    }
                                }
                            }
                            3 -> {
                                CustomiseCentreScreen(
                                    config = config,
                                    onSaveAndApply = { next ->
                                        app.layoutStorage.save(next)
                                        scope.launch { snackbarHostState.showSnackbar("Layout saved & applied to live dialer.") }
                                    },
                                    onResetDefault = {
                                        app.layoutStorage.resetToDefault()
                                        scope.launch { snackbarHostState.showSnackbar("Default layout restored.") }
                                    }
                                )
                            }
                            4 -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!isDefaultDialer) {
                                        Button(
                                            onClick = {
                                                DialerRoleManager.buildRequestRoleIntent(this@MainActivity)
                                                    ?.let { roleLauncher.launch(it) }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Set Dialer 2.0 as Default Phone App")
                                        }
                                    }

                                    Text("Default Outgoing SIM Policy", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SimPolicy.entries.forEach { p ->
                                            FilterChip(
                                                selected = policy == p,
                                                onClick = { app.simRouter.setPolicy(p) },
                                                label = { Text(p.name.replace("_", " "), fontSize = 11.sp) }
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Low-Performance Mode (RMX3241)", color = Color.White, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = config.lowPerformanceMode,
                                            onCheckedChange = {
                                                app.layoutStorage.save(config.copy(lowPerformanceMode = it))
                                            }
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Full-Screen Incoming Calls", color = Color.White, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = config.fullScreenIncoming,
                                            onCheckedChange = {
                                                app.layoutStorage.save(config.copy(fullScreenIncoming = it))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Safe Ask-Every-Time SIM Picker Dialog
                pendingSelection?.let { prompt ->
                    AlertDialog(
                        onDismissRequest = { pendingSelection = null },
                        title = { Text("Select SIM") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                prompt.accounts.forEach { acc ->
                                    Button(
                                        onClick = {
                                            pendingSelection = null
                                            app.simRouter.placeCall(prompt.number, prompt.entryPoint, explicitSimSlotOverride = acc.slotIndex)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("${acc.displayName} · ${acc.carrierName}")
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { pendingSelection = null }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }
}
