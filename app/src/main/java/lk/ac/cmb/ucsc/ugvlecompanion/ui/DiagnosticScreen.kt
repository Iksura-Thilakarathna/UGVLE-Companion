package lk.ac.cmb.ucsc.ugvlecompanion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.CourseSummary
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleEndpoints
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(
    uiState: DiagnosticUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onConnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "UGVLE Companion",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Moodle API Integration Diagnostic",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EndpointInfoCard()

            CredentialsCard(
                uiState = uiState,
                onUsernameChange = onUsernameChange,
                onPasswordChange = onPasswordChange,
                onTogglePasswordVisibility = onTogglePasswordVisibility,
                onConnectClick = onConnectClick,
                onRetryClick = onRetryClick,
                onLogoutClick = onLogoutClick
            )

            StatusOverviewCard(report = uiState.report, isLoading = uiState.isLoading)

            if (uiState.report.errorCategory != DiagnosticErrorCategory.NONE ||
                uiState.report.eLearningCentreChecklist.isNotEmpty()
            ) {
                DiagnosticReportCard(report = uiState.report)
            }

            uiState.report.siteInfo?.let { siteInfo ->
                SiteInformationCard(
                    siteInfo = siteInfo,
                    siteInfoFnAvailable = uiState.report.siteInfoFunctionAvailable,
                    coursesFnAvailable = uiState.report.coursesFunctionAvailable
                )
            }

            CoursesCard(report = uiState.report)
        }
    }
}

@Composable
private fun EndpointInfoCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Official UGVLE Moodle Instance",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = MoodleEndpoints.BASE_URL,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "HTTPS-only POST • Service: ${MoodleEndpoints.MOBILE_SERVICE} • Android Keystore token storage",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    onLogoutClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Student Sign-In",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = uiState.username,
                onValueChange = onUsernameChange,
                label = { Text("UGVLE Username") },
                singleLine = true,
                enabled = !uiState.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = { Text("UGVLE Password") },
                singleLine = true,
                enabled = !uiState.isLoading,
                visualTransformation = if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(
                        onClick = onTogglePasswordVisibility,
                        enabled = !uiState.isLoading
                    ) {
                        Text(if (uiState.isPasswordVisible) "Hide" else "Show")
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
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Running Diagnostic…")
                } else {
                    Text("Connect to UGVLE")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRetryClick,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Retry")
                }
                OutlinedButton(
                    onClick = onLogoutClick,
                    enabled = !uiState.isLoading && (
                        uiState.report.hasStoredToken ||
                            uiState.report.siteInfo != null ||
                            uiState.username.isNotEmpty() ||
                            uiState.password.isNotEmpty()
                        ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Logout")
                }
            }

            Text(
                text = "Passwords are never saved or logged, and the password field clears automatically after each authentication attempt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusOverviewCard(report: DiagnosticReport, isLoading: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }

            StatusLine(
                label = "Authentication",
                state = report.authState,
                message = report.authStatusMessage
            )
            StatusLine(
                label = "REST API",
                state = report.restApiState,
                message = report.restApiStatusMessage
            )
            StatusLine(
                label = "Enrolled Courses",
                state = report.coursesState,
                message = report.coursesStatusMessage
            )
            Text(
                text = "Encrypted token stored: ${if (report.hasStoredToken) "Yes (Android Keystore)" else "No"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusLine(
    label: String,
    state: DiagnosticStageState,
    message: String
) {
    val (bgColor, textColor, badgeText) = when (state) {
        DiagnosticStageState.IDLE -> Triple(
            Color(0xFFEEF1F5),
            Color(0xFF444B54),
            "IDLE"
        )
        DiagnosticStageState.IN_PROGRESS -> Triple(
            Color(0xFFD9E9F8),
            Color(0xFF0B2A47),
            "TESTING"
        )
        DiagnosticStageState.SUCCESS -> Triple(
            Color(0xFFDDF3E4),
            Color(0xFF14532D),
            "OK"
        )
        DiagnosticStageState.FAILED -> Triple(
            Color(0xFFFCE8E6),
            Color(0xFF8C1D18),
            "FAILED"
        )
        DiagnosticStageState.SKIPPED -> Triple(
            Color(0xFFFFF4DB),
            Color(0xFF6B4E00),
            "SKIPPED"
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DiagnosticReportCard(report: DiagnosticReport) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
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
private fun CoursesCard(report: DiagnosticReport) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Enrolled Courses (${report.courses.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            when {
                report.coursesState == DiagnosticStageState.IN_PROGRESS -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
                report.coursesState == DiagnosticStageState.SUCCESS && report.courses.isEmpty() -> {
                    Text(
                        text = "The REST API responded successfully, and the authenticated account has 0 enrolled courses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                report.courses.isNotEmpty() -> {
                    report.courses.forEachIndexed { index, course ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        CourseRow(course = course)
                    }
                }
                else -> {
                    Text(
                        text = "No course data retrieved yet. Connect to UGVLE to verify live course access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseRow(course: CourseSummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = course.fullName,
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

private fun formatAvailability(available: Boolean?): String = when (available) {
    true -> "Available"
    false -> "Not listed / Disabled"
    null -> "Not checked"
}
