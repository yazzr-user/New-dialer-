package com.sonic.dialer2

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.sonic.dialer2.data.CallLogRepository
import com.sonic.dialer2.data.ContactsRepository
import com.sonic.dialer2.data.DeviceCallLogEntry
import com.sonic.dialer2.data.DeviceContact
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.notifications.CallActionReceiver
import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.CallRouteResult
import com.sonic.dialer2.telecom.DialerRoleManager
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.ui.appselection.AppSelectionScreen
import com.sonic.dialer2.ui.demo.DemoCallSimulatorDialog
import com.sonic.dialer2.ui.editor.CustomiseCentreScreen
import com.sonic.dialer2.ui.home.DialerHomeScreen
import com.sonic.dialer2.ui.settings.SettingsCentreScreen
import com.sonic.dialer2.ui.shared.ReusableBackgroundLayer
import com.sonic.dialer2.ui.theme.Dialer2Theme
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import com.sonic.dialer2.ui.theme.parseHexColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {

    private val incomingCallbackNumber = mutableStateOf<String?>(null)
    private val incomingTelNumber = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        val app = application as DialerApplication
        val contactsRepo = ContactsRepository(this)
        val callLogRepo = CallLogRepository(this)

        setContent {
            val config by app.layoutStorage.config.collectAsState()
            val policy by app.simRouter.policy.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val lifecycleOwner = LocalLifecycleOwner.current

            // 4-tab main navigation: 0=Dialer, 1=Customise, 2=Apps, 3=Settings
            var selectedTab by remember { mutableIntStateOf(if (config.rememberLastTab) config.lastTabIndex.coerceIn(0, 3) else 0) }
            var showContactsInDialer by remember { mutableStateOf(false) }
            var showDemoDialog by remember { mutableStateOf(false) }

            var dialed by remember { mutableStateOf("") }
            var contacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
            var recents by remember { mutableStateOf<List<DeviceCallLogEntry>>(emptyList()) }
            var pendingSelection by remember { mutableStateOf<CallRouteResult.NeedsSelection?>(null) }
            var isDefaultDialer by remember { mutableStateOf(DialerRoleManager.isDefaultDialer(this)) }
            var selectedContact by remember { mutableStateOf<DeviceContact?>(null) }

            val accent = parseHexColor(config.palette.accentHex, Color(0xFF3898FF))
            val acceptColor = parseHexColor(config.palette.acceptHex, Color(0xFF16A34A))
            val primaryText = parseHexColor(config.palette.textPrimaryHex, if (config.darkTheme) Color.White else Color(0xFF0F172A))
            val secondaryText = parseHexColor(config.palette.textSecondaryHex, if (config.darkTheme) Color(0xFF94A3B8) else Color(0xFF475569))
            val rootBg = when {
                config.amoledMode -> Color(0xFF000000)
                else -> parseHexColor(config.palette.backgroundHex, if (config.darkTheme) Color(0xFF03050A) else Color(0xFFEEF2F7))
            }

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

            fun initiateCall(number: String, entryPoint: CallEntryPoint, incomingSlot: Int? = null) {
                when (val result = app.simRouter.placeCall(number, entryPoint, incomingSimSlotIgnored = incomingSlot)) {
                    is CallRouteResult.Routed -> {
                        if (config.autoClearAfterCall) dialed = ""
                        scope.launch { snackbarHostState.showSnackbar("Calling $number via ${result.simLabel}") }
                    }
                    is CallRouteResult.NeedsSelection -> pendingSelection = result
                    is CallRouteResult.BlockedUnavailable -> {
                        scope.launch { snackbarHostState.showSnackbar(result.message) }
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        isDefaultDialer = DialerRoleManager.isDefaultDialer(this@MainActivity)
                        scope.launch {
                            contacts = contactsRepo.loadContacts()
                            recents = callLogRepo.loadRecentCalls()
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

            val telNumber = incomingTelNumber.value
            LaunchedEffect(telNumber) {
                if (!telNumber.isNullOrBlank()) {
                    dialed = telNumber
                    selectedTab = 0
                    showContactsInDialer = false
                    incomingTelNumber.value = null
                }
            }

            val cbNumber = incomingCallbackNumber.value
            LaunchedEffect(cbNumber) {
                if (!cbNumber.isNullOrBlank()) {
                    selectedTab = 0
                    showContactsInDialer = false
                    dialed = cbNumber
                    incomingCallbackNumber.value = null
                    initiateCall(cbNumber, CallEntryPoint.NOTIFICATION_ACTION)
                }
            }

            Dialer2Theme(darkTheme = config.darkTheme, palette = config.palette) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = rootBg,
                    bottomBar = {
                        NavigationBar(
                            containerColor = when {
                                config.amoledMode -> Color(0xFF000000)
                                config.darkTheme -> Color(0xEC080E17)
                                else -> Color(0xF5FFFFFF)
                            }
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(painterResource(R.drawable.ic_dialpad), null) },
                                label = { Text("Dialer", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(painterResource(R.drawable.ic_tune), null) },
                                label = { Text("Customise", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(painterResource(R.drawable.ic_contacts), null) },
                                label = { Text("Apps", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(painterResource(R.drawable.ic_sim), null) },
                                label = { Text("Settings", maxLines = 1) }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            // 0: Unified Dialer tab (Collapsible Dialpad + Recents + inline Contacts switcher)
                            0 -> Column(Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (config.amoledMode) Color(0xFF000000) else Color(0x66060B14))
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = !showContactsInDialer,
                                        onClick = { showContactsInDialer = false },
                                        label = { Text("Dialpad & Recents", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = showContactsInDialer,
                                        onClick = { showContactsInDialer = true },
                                        label = { Text("Contacts (${contacts.size})", fontSize = 11.sp) }
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "Demo",
                                        color = accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showDemoDialog = true }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }

                                if (!showContactsInDialer) {
                                    Box(Modifier.weight(1f)) {
                                        DialerHomeScreen(
                                            config = config,
                                            dialedNumber = dialed,
                                            contacts = contacts,
                                            recents = recents,
                                            simPolicy = policy,
                                            assetManager = app.assetManager,
                                            soundHaptic = app.soundHaptic,
                                            onDialedChange = { dialed = it },
                                            onPlaceCall = { number, ep -> initiateCall(number, ep) },
                                            onRefreshRecents = {
                                                scope.launch { recents = callLogRepo.loadRecentCalls() }
                                            },
                                            onToggleSimPolicy = {
                                                val next = when (policy) {
                                                    SimPolicy.ASK_EVERY_TIME -> SimPolicy.SIM_1
                                                    SimPolicy.SIM_1 -> SimPolicy.SIM_2
                                                    SimPolicy.SIM_2 -> SimPolicy.ASK_EVERY_TIME
                                                }
                                                app.simRouter.setPolicy(next)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Outgoing SIM policy: ${next.name.replace("_", " ")}")
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    var search by remember { mutableStateOf("") }
                                    val filtered = contacts.filter {
                                        search.isBlank() || it.name.contains(search, true) || it.number.contains(search)
                                    }
                                    val contactsBg = config.screenBackgrounds["CONTACTS"] ?: config.screenBackgrounds["MAIN"]
                                    val allowBlur = !config.lowPerformanceMode &&
                                        config.performanceProfile != PerformanceProfile.LOW_RAM &&
                                        config.performanceProfile != PerformanceProfile.GAMING &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

                                    Box(Modifier.weight(1f)) {
                                        if (contactsBg != null) {
                                            ReusableBackgroundLayer(bg = contactsBg, darkTheme = config.darkTheme, allowBlur = allowBlur)
                                        }
                                        Column(Modifier.fillMaxSize().padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = search,
                                                    onValueChange = { search = it },
                                                    label = { Text("Search contacts") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(onClick = { scope.launch { contacts = contactsRepo.loadContacts() } }) {
                                                    Icon(painterResource(R.drawable.ic_refresh), contentDescription = "Refresh contacts", tint = primaryText)
                                                }
                                            }
                                            if (filtered.isEmpty()) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    Text(
                                                        "No contacts found.\nGrant Contacts permission inside Settings → Permissions.",
                                                        color = secondaryText,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            } else {
                                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    items(filtered, key = { "${it.id}_${it.number}" }) { c ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .liquidGlassSurface(16.dp, config.darkTheme, config.lowPerformanceMode, config.performanceProfile)
                                                                .clickable { selectedContact = c }
                                                                .padding(12.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (!c.photoUri.isNullOrBlank()) {
                                                                AsyncImage(
                                                                    model = Uri.parse(c.photoUri),
                                                                    contentDescription = c.name,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                                                )
                                                            } else {
                                                                Box(
                                                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        c.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifEmpty { "?" },
                                                                        color = accent,
                                                                        fontWeight = FontWeight.Bold,
                                                                        fontSize = 14.sp
                                                                    )
                                                                }
                                                            }
                                                            Spacer(Modifier.width(12.dp))
                                                            Column(Modifier.weight(1f)) {
                                                                Text(
                                                                    text = if (c.starred) "★ ${c.name}" else c.name,
                                                                    color = primaryText,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(c.number, color = secondaryText, fontSize = 12.sp, maxLines = 1)
                                                            }
                                                            IconButton(onClick = { initiateCall(c.number, CallEntryPoint.CONTACTS) }) {
                                                                Icon(painterResource(R.drawable.ic_call), contentDescription = "Call", tint = acceptColor)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 1: Unified Customise Centre (Full-screen editor + Dynamic Island + Demo + Catalogue)
                            1 -> CustomiseCentreScreen(
                                config = config,
                                isDefaultDialer = isDefaultDialer,
                                onRequestDefaultDialer = {
                                    DialerRoleManager.buildRequestRoleIntent(this@MainActivity)
                                        ?.let { roleLauncher.launch(it) }
                                },
                                onSaveAndApply = { next ->
                                    app.layoutStorage.save(next)
                                    scope.launch { snackbarHostState.showSnackbar("Layout & Island saved & applied.") }
                                },
                                onResetDefault = {
                                    app.layoutStorage.resetToDefault()
                                    scope.launch { snackbarHostState.showSnackbar("Default layout restored.") }
                                },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onLaunchDemo = { showDemoDialog = true }
                            )

                            // 2: Dedicated App Selection Centre (Games vs Normal apps, 4 modes)
                            2 -> AppSelectionScreen(
                                gamingMode = app.gamingMode,
                                darkTheme = config.darkTheme,
                                lowPerformanceMode = config.lowPerformanceMode || config.performanceProfile == PerformanceProfile.LOW_RAM,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )

                            // 3: Dedicated Settings Centre (Defaults, Permissions, Blocklist, Demo/Packs, Updates)
                            3 -> SettingsCentreScreen(
                                config = config,
                                isDefaultDialer = isDefaultDialer,
                                onRequestDefaultDialer = {
                                    DialerRoleManager.buildRequestRoleIntent(this@MainActivity)
                                        ?.let { roleLauncher.launch(it) }
                                },
                                onSaveConfig = { next ->
                                    app.layoutStorage.save(next)
                                },
                                onResetDefault = {
                                    app.layoutStorage.resetToDefault()
                                    scope.launch { snackbarHostState.showSnackbar("Factory defaults restored.") }
                                },
                                onLaunchDemo = { showDemoDialog = true },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }

                // Interactive Demo Call Simulator
                if (showDemoDialog) {
                    DemoCallSimulatorDialog(
                        config = config,
                        assetManager = app.assetManager,
                        onDismiss = { showDemoDialog = false }
                    )
                }

                // Contact Detail Sheet
                selectedContact?.let { contact ->
                    ModalBottomSheet(
                        onDismissRequest = { selectedContact = null },
                        containerColor = if (config.darkTheme) Color(0xFF0E1624) else Color(0xFFF8FAFC)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                if (contact.starred) "★ ${contact.name}" else contact.name,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                            Text(contact.number, color = secondaryText, fontSize = 14.sp)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp)
                            ) {
                                Button(
                                    onClick = {
                                        selectedContact = null
                                        initiateCall(contact.number, CallEntryPoint.CONTACTS)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = acceptColor),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Call") }
                                OutlinedButton(
                                    onClick = {
                                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("number", contact.number))
                                        selectedContact = null
                                        scope.launch { snackbarHostState.showSnackbar("Number copied.") }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Copy") }
                                OutlinedButton(
                                    onClick = {
                                        dialed = contact.number
                                        showContactsInDialer = false
                                        selectedTab = 0
                                        selectedContact = null
                                    }
                                ) { Text("Dial") }
                            }
                        }
                    }
                }

                // Ask Every Time SIM Picker Dialog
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val cb = intent.getStringExtra(CallActionReceiver.EXTRA_NUMBER)
        if (!cb.isNullOrBlank()) {
            incomingCallbackNumber.value = cb
            return
        }
        val data = intent.data
        if (data?.scheme == "tel" && !data.schemeSpecificPart.isNullOrBlank()) {
            incomingTelNumber.value = data.schemeSpecificPart
        }
    }
}
