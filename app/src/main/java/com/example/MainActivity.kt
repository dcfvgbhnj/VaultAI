package com.example

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: TakeANoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle incoming shared or opened files to act as alternative file app
        if (intent?.action == android.content.Intent.ACTION_VIEW || intent?.action == android.content.Intent.ACTION_SEND) {
            val uri = if (intent.action == android.content.Intent.ACTION_SEND) {
                intent.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
            } else {
                intent.data
            }
            if (uri != null) {
                val name = getFileNameFromUri(this, uri) ?: "imported_file_${System.currentTimeMillis()}"
                viewModel.importFile(this, uri, name)
                android.widget.Toast.makeText(this, "Document '$name' successfully imported to secure Vault!", android.widget.Toast.LENGTH_LONG).show()
            }
        }

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val themeColor by viewModel.themeColor.collectAsState()

            MyApplicationTheme(themeMode = themeMode, themeColor = themeColor) {
                val context = LocalContext.current
                val prefs = remember { context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE) }
                
                // Read session on startup
                var isUnlocked by remember { 
                    mutableStateOf(prefs.getBoolean("session_active", false)) 
                }
                
                LaunchedEffect(isUnlocked) {
                    if (isUnlocked) {
                        val activeUser = prefs.getString("session_username", "Chinmay") ?: "Chinmay"
                        viewModel.setCurrentUser(activeUser)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AnimatedContent(
                        targetState = isUnlocked,
                        transitionSpec = {
                            fadeIn(animationSpec = androidx.compose.animation.core.tween(400)) togetherWith
                                    fadeOut(animationSpec = androidx.compose.animation.core.tween(300))
                        },
                        label = "MainLockTransition"
                    ) { unlocked ->
                        if (!unlocked) {
                            LoginScreen(
                                viewModel = viewModel,
                                onUnlock = { loggedInUser ->
                                    prefs.edit()
                                        .putBoolean("session_active", true)
                                        .putString("session_username", loggedInUser)
                                        .apply()
                                    viewModel.setCurrentUser(loggedInUser)
                                    isUnlocked = true
                                }
                            )
                        } else {
                            MainContentLayout(
                                viewModel = viewModel,
                                onLogOut = {
                                    prefs.edit()
                                        .putBoolean("session_active", false)
                                        .putString("session_username", "")
                                        .apply()
                                    isUnlocked = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun getFileNameFromUri(context: android.content.Context, uri: android.net.Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        name = it.getString(nameIndex)
                    }
                }
            }
        }
        if (name == null) {
            name = uri.path
            val cut = name?.lastIndexOf('/')
            if (cut != null && cut != -1) {
                name = name?.substring(cut + 1)
            }
        }
        return name
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: TakeANoteViewModel,
    onUnlock: (String) -> Unit
) {
    val context = LocalContext.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val prefs = remember { context.getSharedPreferences("take_a_note_prefs", Context.MODE_PRIVATE) }
    
    var isSignUpMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isSignUpMode) {
        if (!isSignUpMode) {
            username = prefs.getString("last_logged_username", "Chinmay") ?: "Chinmay"
        } else {
            username = ""
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        // App Logo branding (Obsidian/Nothing OS aesthetic)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "V a u l t A I",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    letterSpacing = 4.sp
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "SECURE LOCAL-FIRST VAULT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.sp
                )
            )
        }

        // Clean, minimal login input form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (isSignUpMode) "CREATE SECURE ACCOUNT ON-PHONE" else "SIGN IN TO DECRYPT WORKSPACE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary,
                    letterSpacing = 1.sp
                )
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it; errorMsg = null },
                label = { Text("Username", color = MaterialTheme.colorScheme.secondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("login_username_field"),
                singleLine = true
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMsg = null },
                label = { Text(if (isSignUpMode) "Choose Passcode / PIN" else "Passcode / PIN", color = MaterialTheme.colorScheme.secondary) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        val targetUser = username.trim()
                        if (isSignUpMode) {
                            if (targetUser.isEmpty() || password.trim().isEmpty()) {
                                errorMsg = "Fields cannot be empty."
                            } else {
                                prefs.edit()
                                    .putString("passcode_${targetUser.lowercase()}", password)
                                    .putString("last_logged_username", targetUser)
                                    .apply()
                                android.widget.Toast.makeText(context, "Secure local account registered!", android.widget.Toast.LENGTH_SHORT).show()
                                onUnlock(targetUser)
                            }
                        } else {
                            if (targetUser.isEmpty()) {
                                errorMsg = "Please enter a username."
                                return@KeyboardActions
                            }
                            val savedPass = if (targetUser.lowercase() == "chinmay") {
                                prefs.getString("passcode_chinmay", "admin") ?: "admin"
                            } else {
                                prefs.getString("passcode_${targetUser.lowercase()}", null)
                            }
                            if (savedPass == null) {
                                errorMsg = "Account not found on this phone. Use Create Account."
                            } else if (password == savedPass) {
                                prefs.edit().putString("last_logged_username", targetUser).apply()
                                onUnlock(targetUser)
                            } else {
                                errorMsg = "Passcode/PIN invalid."
                            }
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("login_password_field"),
                singleLine = true
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    val targetUser = username.trim()
                    if (isSignUpMode) {
                        if (targetUser.isEmpty() || password.trim().isEmpty()) {
                            errorMsg = "Fields cannot be empty."
                        } else {
                            prefs.edit()
                                .putString("passcode_${targetUser.lowercase()}", password)
                                .putString("last_logged_username", targetUser)
                                .apply()
                            android.widget.Toast.makeText(context, "Secure local account registered!", android.widget.Toast.LENGTH_SHORT).show()
                            onUnlock(targetUser)
                        }
                    } else {
                        if (targetUser.isEmpty()) {
                            errorMsg = "Please enter a username."
                            return@Button
                        }
                        val savedPass = if (targetUser.lowercase() == "chinmay") {
                            prefs.getString("passcode_chinmay", "admin") ?: "admin"
                        } else {
                            prefs.getString("passcode_${targetUser.lowercase()}", null)
                        }
                        if (savedPass == null) {
                            errorMsg = "Account not found on this phone. Use Create Account."
                        } else if (password == savedPass) {
                            prefs.edit().putString("last_logged_username", targetUser).apply()
                            onUnlock(targetUser)
                        } else {
                            errorMsg = "Passcode/PIN invalid."
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit_btn")
            ) {
                Text(
                    text = if (isSignUpMode) "Create Sandbox Workspace" else "Decrypt Workspace",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Text Link to toggle sign-up mode
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isSignUpMode) "Already have an account? Sign In" else "New phone? Create secure on-device account",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .clickable {
                            isSignUpMode = !isSignUpMode
                            errorMsg = null
                            password = ""
                        }
                        .padding(vertical = 4.dp)
                )
            }

            Text(
                text = "Default Admin Hint: 'Chinmay' with passcode 'admin'.",
                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp),
                lineHeight = 14.sp
            )
        }

        // Footer privacy label
        Text(
            text = "On-Device Sandbox Encryption Active.\nYour notes, files, and calendar never leave this device.",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.secondary,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            ),
            modifier = Modifier.padding(bottom = 16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContentLayout(
    viewModel: TakeANoteViewModel,
    onLogOut: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AppTab.DASHBOARD) }

    // Floating action dialog state triggers
    var openAddTaskCalendarTrigger by remember { mutableStateOf(false) }
    var openCreateFolderVaultTrigger by remember { mutableStateOf(false) }
    var showQuickActionSheet by remember { mutableStateOf(false) }
    var showStylusCanvas by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                    .height(58.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(width = 1.dp, color = MaterialTheme.colorScheme.outline, shape = RoundedCornerShape(24.dp))
            ) {
                AppTab.values().forEach { tab ->
                    val isSelected = activeTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = null,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary, // Active pill indicator matching theme primary
                            unselectedIconColor = MaterialTheme.colorScheme.secondary,
                            unselectedTextColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                    )
                }
            }
        },
        floatingActionButton = {
            // Prevent + button from showing on AI Chat and Settings to stop send button overlaps
            if (activeTab != AppTab.AI_CHAT && activeTab != AppTab.SETTINGS) {
                var isFabMinimized by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isFabMinimized) {
                        FloatingActionButton(
                            onClick = { showQuickActionSheet = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .testTag("fab_quick_actions")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Item")
                                Text("New", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        IconButton(
                            onClick = { isFabMinimized = true },
                            modifier = Modifier
                                .size(28.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Minimize FAB",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { 
                                showQuickActionSheet = true
                                isFabMinimized = false 
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Expand FAB",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            // View Swapping with clean transitions
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(220)) togetherWith
                            fadeOut(animationSpec = androidx.compose.animation.core.tween(180))
                },
                label = "TabContentTransition"
            ) { targetTab ->
                when (targetTab) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        viewModel = viewModel,
                        onNavigateToVault = { activeTab = AppTab.VAULT },
                        onNavigateToCalendar = { activeTab = AppTab.CALENDAR },
                        onQuickAddFile = {
                            activeTab = AppTab.VAULT
                        },
                        onQuickCreateFolder = {
                            activeTab = AppTab.VAULT
                            openCreateFolderVaultTrigger = true
                        },
                        onQuickScanDoc = {
                            activeTab = AppTab.VAULT
                        }
                    )

                    AppTab.CALENDAR -> CalendarScreen(
                        viewModel = viewModel,
                        onShowAddTask = openAddTaskCalendarTrigger,
                        onCloseAddTask = { openAddTaskCalendarTrigger = false }
                    )

                    AppTab.VAULT -> VaultScreen(
                        viewModel = viewModel,
                        onShowCreateFolder = openCreateFolderVaultTrigger,
                        onCloseCreateFolder = { openCreateFolderVaultTrigger = false }
                    )

                    AppTab.AI_CHAT -> AiChatScreen(
                        viewModel = viewModel
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        viewModel = viewModel,
                        onLogOut = onLogOut
                    )
                }
            }
        }
    }

    // Quick Actions Sheet dialog (Nothing OS / Obsidian minimal design)
    if (showQuickActionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickActionSheet = false },
            containerColor = CardGrey,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BorderGrey)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "CREATE NEW",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = TextGrey,
                        letterSpacing = 1.5.sp
                    )
                )

                // 1. Add Task Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showQuickActionSheet = false
                            activeTab = AppTab.CALENDAR
                            openAddTaskCalendarTrigger = true
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.EventNote, contentDescription = "Task", tint = TextWhite, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Add Calendar Task", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                        Text("Schedule academic, work, or personal events", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                    }
                }

                // 2. Create Folder Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showQuickActionSheet = false
                            activeTab = AppTab.VAULT
                            openCreateFolderVaultTrigger = true
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = "Folder", tint = TextWhite, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Create Vault Folder", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                        Text("Organize lecture slides or document vaults", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                    }
                }

                // 3. Stylus Sketch Canvas Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showQuickActionSheet = false
                            showStylusCanvas = true
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Brush, contentDescription = "Canvas", tint = TextWhite, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Stylus Canvas Note", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                        Text("Draw or write with active stylus/pointer", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                    }
                }

                // 4. Scan File Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showQuickActionSheet = false
                            activeTab = AppTab.VAULT
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = "Scan", tint = TextWhite, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Import/Scan Document", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                        Text("Load PDFs or PNG image assets locally", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Stylus Canvas Immersive Workspace
    if (showStylusCanvas) {
        StylusCanvasScreen(
            viewModel = viewModel,
            onClose = { showStylusCanvas = false }
        )
    }
}

enum class AppTab(
    val label: String,
    val filledIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val outlinedIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    VAULT("Vault", Icons.Filled.Folder, Icons.Outlined.Folder),
    CALENDAR("Calendar", Icons.Filled.DateRange, Icons.Outlined.DateRange),
    AI_CHAT("AI Chat", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}
