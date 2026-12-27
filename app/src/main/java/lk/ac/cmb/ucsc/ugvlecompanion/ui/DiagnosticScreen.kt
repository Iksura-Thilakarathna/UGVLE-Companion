package lk.ac.cmb.ucsc.ugvlecompanion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.CourseSummary
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleEndpoints
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.NotificationSoundOption
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAvailability
import lk.ac.cmb.ucsc.ugvlecompanion.ui.theme.UcscCardBorder
import lk.ac.cmb.ucsc.ugvlecompanion.ui.theme.UcscVerifiedGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(
    uiState: DiagnosticUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onConnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onBiometricVerifyClick: () -> Unit = {},
    onSelectNotificationSound: (NotificationSoundOption) -> Unit = {},
    onToggleDiagnosticAlerts: (Boolean) -> Unit = {},
    onPreviewSoundClick: () -> Unit = {},
    onTestNotificationClick: () -> Unit = {}
) {
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val showScrollToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 1 ||
                (listState.firstVisibleItemIndex == 1 && listState.firstVisibleItemScrollOffset > 280)
        }
    }

    var wasLoading by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoading) {
        if (wasLoading && !uiState.isLoading && uiState.report.authState != DiagnosticStageState.IDLE) {
            listState.animateScrollToItem(index = 2)
        }
        wasLoading = uiState.isLoading
    }

    var showEndpointsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val copyBaseUrl = remember(clipboardManager, snackbarHostState) {
        {
            clipboardManager.setText(AnnotatedString(MoodleEndpoints.BASE_URL))
            scope.launch {
                snackbarHostState.showSnackbar("Copied ${MoodleEndpoints.BASE_URL}")
            }
            Unit
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showScrollToTop,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.ArrowUp,
                        contentDescription = "Scroll to top",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { showEndpointsDialog = true }) {
                        Icon(
                            imageVector = DiagnosticIcons.Menu,
                            contentDescription = "Endpoints and Security Info",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UcscCrestEmblem()
                        Column {
                            Text(
                                text = "UGVLE Companion",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Moodle API Integration Diagnostic",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = DiagnosticIcons.Settings,
                            contentDescription = "Diagnostic Configuration",
                            tint = Color.White
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = DiagnosticIcons.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Copy UGVLE URL") },
                                onClick = {
                                    showOverflowMenu = false
                                    copyBaseUrl()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Retry REST Check") },
                                enabled = !uiState.isLoading,
                                onClick = {
                                    showOverflowMenu = false
                                    onRetryClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Token & Logout") },
                                enabled = !uiState.isLoading,
                                onClick = {
                                    showOverflowMenu = false
                                    onLogoutClick()
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            flingBehavior = ScrollableDefaults.flingBehavior(),
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 14.dp,
                bottom = 72.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "endpoint_info", contentType = "endpoint_card") {
                EndpointInfoCard(onCopyUrlClick = copyBaseUrl)
            }

            item(key = "credentials", contentType = "credentials_card") {
                CredentialsCard(
                    uiState = uiState,
                    onUsernameChange = onUsernameChange,
                    onPasswordChange = onPasswordChange,
                    onTogglePasswordVisibility = onTogglePasswordVisibility,
                    onConnectClick = onConnectClick,
                    onRetryClick = onRetryClick,
                    onLogoutClick = onLogoutClick,
                    onToggleBiometricLock = onToggleBiometricLock,
                    onBiometricVerifyClick = onBiometricVerifyClick
                )
            }

            item(key = "diagnostic_status", contentType = "status_card") {
                StatusOverviewCard(uiState = uiState)
            }

            item(key = "notification_sounds", contentType = "sound_card") {
                NotificationSoundCard(
                    selectedSound = uiState.selectedNotificationSound,
                    alertsEnabled = uiState.areDiagnosticAlertsEnabled,
                    onSelectSound = onSelectNotificationSound,
                    onToggleAlerts = onToggleDiagnosticAlerts,
                    onPreviewClick = onPreviewSoundClick,
                    onTestNotificationClick = onTestNotificationClick
                )
            }

            if (uiState.report.errorCategory != DiagnosticErrorCategory.NONE ||
                uiState.report.eLearningCentreChecklist.isNotEmpty()
            ) {
                item(key = "failure_report", contentType = "report_card") {
                    DiagnosticReportCard(report = uiState.report)
                }
            }

            uiState.report.siteInfo?.let { siteInfo ->
                item(key = "site_info", contentType = "site_info_card") {
                    SiteInformationCard(
                        siteInfo = siteInfo,
                        siteInfoFnAvailable = uiState.report.siteInfoFunctionAvailable,
                        coursesFnAvailable = uiState.report.coursesFunctionAvailable
                    )
                }
            }

            item(key = "courses_header", contentType = "courses_header") {
                CoursesHeaderCard(report = uiState.report)
            }

            if (uiState.report.courses.isNotEmpty()) {
                itemsIndexed(
                    items = uiState.report.courses,
                    key = { _, course -> "course_${course.id}" },
                    contentType = { _, _ -> "course_item" }
                ) { index, course ->
                    CourseItemCard(course = course, index = index)
                }
            }
        }
    }

    if (showEndpointsDialog) {
        InfoDialog(
            title = "Moodle Diagnostic Endpoints",
            onDismiss = { showEndpointsDialog = false },
            lines = listOf(
                "Base URL: ${MoodleEndpoints.BASE_URL}",
                "Auth Token POST: ${MoodleEndpoints.TOKEN_URL}",
                "REST Server POST: ${MoodleEndpoints.REST_URL}",
                "Mobile Service: ${MoodleEndpoints.MOBILE_SERVICE}",
                "Tested Functions: ${MoodleEndpoints.FN_GET_SITE_INFO}, ${MoodleEndpoints.FN_GET_USERS_COURSES}"
            )
        )
    }

    if (showSettingsDialog) {
        InfoDialog(
            title = "Security & Diagnostic Policy",
            onDismiss = { showSettingsDialog = false },
            lines = listOf(
                "Transport: HTTPS-only (cleartext traffic blocked)",
                "Credential Handling: Sent via POST body only; password never stored or logged",
                "Token Storage: Android Keystore AES-256-GCM",
                "Active Token Stored: ${if (uiState.report.hasStoredToken) "Yes" else "No"}",
                "Biometric Hardware: ${uiState.biometricAvailability.summary}",
                "Biometric Session Lock: ${if (uiState.isBiometricLockEnabled) "Enabled" else "Disabled"}",
                "Notification Sound: ${uiState.selectedNotificationSound.label}"
            )
        )
    }
}

@Composable
private fun InfoDialog(
    title: String,
    lines: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, UcscCardBorder)
    ) {
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EndpointInfoCard(onCopyUrlClick: () -> Unit) {
    SectionCard {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.VerifiedBadge,
                    contentDescription = null,
                    tint = UcscVerifiedGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Official UCSC Moodle Instance",
                    style = MaterialTheme.typography.labelLarge,
                    color = UcscVerifiedGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = MoodleEndpoints.BASE_URL,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onCopyUrlClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.ContentCopy,
                        contentDescription = "Copy UGVLE URL",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MetaChip(icon = DiagnosticIcons.Lock, text = "HTTPS-only POST")
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetaChip(
                    icon = DiagnosticIcons.Settings,
                    text = "Service: ${MoodleEndpoints.MOBILE_SERVICE}"
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetaChip(
                    icon = DiagnosticIcons.KeystoreCard,
                    text = "Keystore Token Storage"
                )
            }
        }
    }
}

@Composable
private fun MetaChip(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CredentialsCard(
    uiState: DiagnosticUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onConnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onBiometricVerifyClick: () -> Unit
) {
    val fieldShape = RoundedCornerShape(12.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )

    SectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.SchoolUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Student Sign-In",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedTextField(
                value = uiState.username,
                onValueChange = onUsernameChange,
                placeholder = { Text("UGVLE Username") },
                leadingIcon = {
                    Icon(
                        imageVector = DiagnosticIcons.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                singleLine = true,
                enabled = !uiState.isLoading,
                shape = fieldShape,
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                placeholder = { Text("UGVLE Password") },
                leadingIcon = {
                    Icon(
                        imageVector = DiagnosticIcons.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                singleLine = true,
                enabled = !uiState.isLoading,
                shape = fieldShape,
                colors = fieldColors,
                visualTransformation = if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(
                        onClick = onTogglePasswordVisibility,
                        enabled = !uiState.isLoading,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isPasswordVisible) {
                                DiagnosticIcons.VisibilityOff
                            } else {
                                DiagnosticIcons.Visibility
                            },
                            contentDescription = if (uiState.isPasswordVisible) "Hide password" else "Show password",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.isPasswordVisible) "Hide" else "Show",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onConnectClick() }),
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.inputError != null) {
                Text(
                    text = uiState.inputError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = onConnectClick,
                enabled = !uiState.isLoading,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Running Diagnostic…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(
                        imageVector = DiagnosticIcons.LoginArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect to UGVLE", fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRetryClick,
                    enabled = !uiState.isLoading,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry", color = MaterialTheme.colorScheme.onSurface)
                }

                val logoutEnabled = !uiState.isLoading && (
                    uiState.report.hasStoredToken ||
                        uiState.report.siteInfo != null ||
                        uiState.username.isNotEmpty() ||
                        uiState.password.isNotEmpty()
                    )

                OutlinedButton(
                    onClick = onLogoutClick,
                    enabled = logoutEnabled,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.LogoutArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Logout")
                }
            }

            BiometricSecuritySection(
                uiState = uiState,
                onToggleBiometricLock = onToggleBiometricLock,
                onBiometricVerifyClick = onBiometricVerifyClick
            )

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Text(
                    text = "Passwords are never saved or logged. The password field clears automatically after each authentication attempt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BiometricSecuritySection(
    uiState: DiagnosticUiState,
    onToggleBiometricLock: (Boolean) -> Unit,
    onBiometricVerifyClick: () -> Unit
) {
    val isLockedWithToken = uiState.report.hasStoredToken && !uiState.isSessionUnlocked

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = Color(0xFFECEEF2))

        if (isLockedWithToken) {
            OutlinedButton(
                onClick = onBiometricVerifyClick,
                enabled = !uiState.isLoading,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Unlock Session with Fingerprint / Biometrics",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = DiagnosticIcons.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Fingerprint / Biometric Lock",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = uiState.biometricStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = uiState.isBiometricLockEnabled,
                onCheckedChange = onToggleBiometricLock,
                enabled = !uiState.isLoading,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        if (!isLockedWithToken && uiState.biometricAvailability == BiometricAvailability.AVAILABLE) {
            OutlinedButton(
                onClick = onBiometricVerifyClick,
                enabled = !uiState.isLoading,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Verify Fingerprint / Biometrics",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationSoundCard(
    selectedSound: NotificationSoundOption,
    alertsEnabled: Boolean,
    onSelectSound: (NotificationSoundOption) -> Unit,
    onToggleAlerts: (Boolean) -> Unit,
    onPreviewClick: () -> Unit,
    onTestNotificationClick: () -> Unit
) {
    SectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = DiagnosticIcons.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notification Sounds",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Alert chime: ${selectedSound.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = onToggleAlerts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NotificationSoundOption.entries.forEach { option ->
                    val isSelected = option == selectedSound
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectSound(option) },
                        label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewClick,
                    enabled = selectedSound != NotificationSoundOption.SILENT,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onTestNotificationClick,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Alert", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StatusOverviewCard(uiState: DiagnosticUiState) {
    val report = uiState.report
    val isLoading = uiState.isLoading
    SectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Diagnostic Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (isLoading) {
                    StatusPillBadge(
                        text = "Testing",
                        bgColor = Color(0xFFD9E9F8),
                        dotColor = Color(0xFF1F4E79),
                        textColor = Color(0xFF0B2A47)
                    )
                } else {
                    StatusPillBadge(
                        text = "Status",
                        bgColor = Color(0xFFEEF1F5),
                        dotColor = Color(0xFF6B7280),
                        textColor = Color(0xFF444B54)
                    )
                }
            }

            StatusRow(
                icon = if (report.authState == DiagnosticStageState.SUCCESS) {
                    DiagnosticIcons.Person
                } else {
                    DiagnosticIcons.PersonOff
                },
                label = "Authentication",
                message = report.authStatusMessage,
                state = report.authState
            )
            HorizontalDivider(color = Color(0xFFECEEF2))

            StatusRow(
                icon = DiagnosticIcons.Cloud,
                label = "REST API",
                message = report.restApiStatusMessage,
                state = report.restApiState
            )
            HorizontalDivider(color = Color(0xFFECEEF2))

            StatusRow(
                icon = DiagnosticIcons.BookOpen,
                label = "Enrolled Courses",
                message = report.coursesStatusMessage,
                state = report.coursesState
            )
            HorizontalDivider(color = Color(0xFFECEEF2))

            TokenStoredRow(hasStoredToken = report.hasStoredToken)
            HorizontalDivider(color = Color(0xFFECEEF2))

            BiometricStatusRow(uiState = uiState)
        }
    }
}

@Composable
private fun StatusRow(
    icon: ImageVector,
    label: String,
    message: String,
    state: DiagnosticStageState
) {
    val (bgColor, dotColor, textColor, badgeText) = when (state) {
        DiagnosticStageState.IDLE -> Quad(
            Color(0xFFEEF1F5),
            Color(0xFF8C95A3),
            Color(0xFF444B54),
            "IDLE"
        )
        DiagnosticStageState.IN_PROGRESS -> Quad(
            Color(0xFFD9E9F8),
            Color(0xFF1F4E79),
            Color(0xFF0B2A47),
            "TESTING"
        )
        DiagnosticStageState.SUCCESS -> Quad(
            Color(0xFFDDF3E4),
            Color(0xFF1B7A43),
            Color(0xFF14532D),
            "OK"
        )
        DiagnosticStageState.FAILED -> Quad(
            Color(0xFFFCE8E6),
            Color(0xFFB3261E),
            Color(0xFF8C1D18),
            "FAILED"
        )
        DiagnosticStageState.SKIPPED -> Quad(
            Color(0xFFFFF4DB),
            Color(0xFFB45309),
            Color(0xFF6B4E00),
            "SKIPPED"
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatusPillBadge(
            text = badgeText,
            bgColor = bgColor,
            dotColor = dotColor,
            textColor = textColor
        )
    }
}

@Composable
private fun TokenStoredRow(hasStoredToken: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = DiagnosticIcons.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Encrypted Token Stored",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasStoredToken) "Stored in Android Keystore" else "No token stored",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasStoredToken) {
            StatusPillBadge(
                text = "YES",
                bgColor = Color(0xFFDDF3E4),
                dotColor = Color(0xFF1B7A43),
                textColor = Color(0xFF14532D)
            )
        } else {
            StatusPillBadge(
                text = "NO",
                bgColor = Color(0xFFEEF1F5),
                dotColor = Color(0xFF8C95A3),
                textColor = Color(0xFF444B54)
            )
        }
    }
}

@Composable
private fun BiometricStatusRow(uiState: DiagnosticUiState) {
    val (bgColor, dotColor, textColor, badgeText) = when {
        uiState.report.hasStoredToken && uiState.isBiometricLockEnabled && !uiState.isSessionUnlocked -> Quad(
            Color(0xFFFFF4DB),
            Color(0xFFB45309),
            Color(0xFF6B4E00),
            "LOCKED"
        )
        uiState.isBiometricLockEnabled -> Quad(
            Color(0xFFDDF3E4),
            Color(0xFF1B7A43),
            Color(0xFF14532D),
            "ACTIVE"
        )
        uiState.biometricAvailability == BiometricAvailability.AVAILABLE -> Quad(
            Color(0xFFD9E9F8),
            Color(0xFF1F4E79),
            Color(0xFF0B2A47),
            "READY"
        )
        else -> Quad(
            Color(0xFFEEF1F5),
            Color(0xFF8C95A3),
            Color(0xFF444B54),
            "N/A"
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = DiagnosticIcons.Fingerprint,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Biometric Protection",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = uiState.biometricStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatusPillBadge(
            text = badgeText,
            bgColor = bgColor,
            dotColor = dotColor,
            textColor = textColor
        )
    }
}

@Composable
private fun StatusPillBadge(
    text: String,
    bgColor: Color,
    dotColor: Color,
    textColor: Color
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DiagnosticReportCard(report: DiagnosticReport) {
    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Failure Diagnostic Report",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = "Category: ${report.errorCategory.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (report.httpStatusCode != null || report.moodleErrorCode != null) {
                val httpPart = report.httpStatusCode?.let { "HTTP $it" } ?: "HTTP N/A"
                val codePart = report.moodleErrorCode?.let { "Moodle code: $it" } ?: "No Moodle error code"
                Text(
                    text = "$httpPart • $codePart",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (!report.sanitizedDiagnosticDetail.isNullOrBlank()) {
                Text(
                    text = report.sanitizedDiagnosticDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            if (report.eLearningCentreChecklist.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.25f)
                )
                Text(
                    text = "What to check with the UCSC e-Learning Centre",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                report.eLearningCentreChecklist.forEach { item ->
                    Text(
                        text = "• $item",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun SiteInformationCard(
    siteInfo: SiteInfo,
    siteInfoFnAvailable: Boolean?,
    coursesFnAvailable: Boolean?
) {
    SectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Site Information (${MoodleEndpoints.FN_GET_SITE_INFO})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            KeyValueRow("Site Name", siteInfo.siteName)
            KeyValueRow("Full Name", siteInfo.fullName)
            KeyValueRow("Username", siteInfo.username)
            KeyValueRow("Moodle User ID", siteInfo.userId.toString())
            siteInfo.moodleRelease?.let { KeyValueRow("Moodle Release", it) }
            siteInfo.moodleVersion?.let { KeyValueRow("Moodle Version", it) }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Available Functions Inspection",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            KeyValueRow(
                "Total Functions Listed",
                siteInfo.availableFunctions.size.toString()
            )
            KeyValueRow(
                MoodleEndpoints.FN_GET_SITE_INFO,
                formatAvailability(siteInfoFnAvailable)
            )
            KeyValueRow(
                MoodleEndpoints.FN_GET_USERS_COURSES,
                formatAvailability(coursesFnAvailable)
            )
        }
    }
}

@Composable
private fun CoursesHeaderCard(report: DiagnosticReport) {
    SectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = DiagnosticIcons.BooksShelf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enrolled Courses (${report.courses.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (report.courses.isEmpty() && report.coursesState != DiagnosticStageState.IN_PROGRESS) {
                        val emptyText = if (report.coursesState == DiagnosticStageState.SUCCESS) {
                            "The REST API responded successfully, and the authenticated account has 0 enrolled courses."
                        } else {
                            "No course data retrieved yet. Connect to UGVLE to verify live course access."
                        }
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (report.courses.isNotEmpty()) {
                        Text(
                            text = "Retrieved from UGVLE REST API",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.coursesState == DiagnosticStageState.IN_PROGRESS) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CourseItemCard(course: CourseSummary, index: Int) {
    SectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${index + 1}. ${course.fullName}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${course.shortName} • Course ID: ${course.id}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )
            val details = buildList {
                course.visible?.let { add(if (it) "Visible" else "Hidden") }
                course.format?.let { add("Format: $it") }
                course.progress?.let { add("Progress: ${it.toInt()}%") }
                course.enrolledUserCount?.let { add("Enrolled: $it") }
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.55f)
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun formatAvailability(available: Boolean?): String = when (available) {
    true -> "Available"
    false -> "Not listed / Disabled"
    null -> "Not checked"
}
