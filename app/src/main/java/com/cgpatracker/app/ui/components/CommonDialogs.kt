package com.cgpatracker.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.R
import com.cgpatracker.app.data.AppUpdateChecker
import com.cgpatracker.app.data.AppUpdateInfo
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UgcGradingScale
import com.cgpatracker.app.domain.model.UserProfile
import com.cgpatracker.app.ui.theme.AmberWarningContainerDark
import com.cgpatracker.app.ui.theme.AmberWarningContainerLight
import com.cgpatracker.app.ui.theme.AmberWarningDark
import com.cgpatracker.app.ui.theme.AmberWarningLight
import com.cgpatracker.app.ui.theme.CrimsonErrorContainerDark
import com.cgpatracker.app.ui.theme.CrimsonErrorContainerLight
import com.cgpatracker.app.ui.theme.CrimsonErrorDark
import com.cgpatracker.app.ui.theme.CrimsonErrorLight
import com.cgpatracker.app.ui.theme.EmeraldSuccessContainerDark
import com.cgpatracker.app.ui.theme.EmeraldSuccessContainerLight
import com.cgpatracker.app.ui.theme.EmeraldSuccessDark
import com.cgpatracker.app.ui.theme.EmeraldSuccessLight
import com.cgpatracker.app.ui.theme.LocalIsDarkTheme
import java.io.File
import java.util.UUID

@Composable
fun GradeBadge(
    grade: String,
    gradePoint: Double,
    modifier: Modifier = Modifier,
    showDropdownArrow: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = when {
        gradePoint >= 3.50 -> if (isDark) {
            EmeraldSuccessContainerDark to EmeraldSuccessDark
        } else {
            EmeraldSuccessContainerLight to EmeraldSuccessLight
        }
        gradePoint >= 3.00 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        gradePoint >= 2.25 -> if (isDark) {
            AmberWarningContainerDark to AmberWarningDark
        } else {
            AmberWarningContainerLight to AmberWarningLight
        }
        else -> if (isDark) {
            CrimsonErrorContainerDark to CrimsonErrorDark
        } else {
            CrimsonErrorContainerLight to CrimsonErrorLight
        }
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = grade,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = "· ${CgpaCalculator.formatGpa(gradePoint)}",
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.9f)
            )
            if (showDropdownArrow) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Change Grade",
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ThemeSelectorDialog(
    currentMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOptionRow(
                    title = "Follow System Settings",
                    subtitle = "Automatically match device theme",
                    icon = Icons.Rounded.SettingsBrightness,
                    selected = currentMode == ThemeMode.SYSTEM,
                    onClick = {
                        onSelect(ThemeMode.SYSTEM)
                        onDismiss()
                    }
                )
                ThemeOptionRow(
                    title = "Light Mode",
                    subtitle = "Clean daylight academic palette",
                    icon = Icons.Rounded.LightMode,
                    selected = currentMode == ThemeMode.LIGHT,
                    onClick = {
                        onSelect(ThemeMode.LIGHT)
                        onDismiss()
                    }
                )
                ThemeOptionRow(
                    title = "Dark Mode",
                    subtitle = "Low-glare dark slate palette",
                    icon = Icons.Rounded.DarkMode,
                    selected = currentMode == ThemeMode.DARK,
                    onClick = {
                        onSelect(ThemeMode.DARK)
                        onDismiss()
                    }
                )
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
private fun ThemeOptionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

@Composable
fun AccountProfileDialog(
    user: UserProfile,
    isFirebaseConfigured: Boolean,
    onOpenDeveloperInfo: () -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(user.userName.ifBlank { "Student Profile" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileInfoRow("University", user.universityName.ifBlank { "—" })
                ProfileInfoRow("Student ID", user.studentId)
                if (user.email.isNotBlank()) {
                    ProfileInfoRow("Email", user.email)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isFirebaseConfigured) {
                                Icons.Rounded.CloudDone
                            } else {
                                Icons.Rounded.CloudOff
                            },
                            contentDescription = null,
                            tint = if (isFirebaseConfigured) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isFirebaseConfigured) {
                                "Cloud Sync Active"
                            } else {
                                "Offline"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenDeveloperInfo()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Developer Info")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onLogout()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun DeveloperInfoDialog(
    currentVersion: String,
    isCheckingUpdate: Boolean,
    updateFeedback: String?,
    updateFeedbackIsError: Boolean,
    onCheckForUpdates: () -> Unit,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val telegramUrl = "https://t.me/hadiuzzamanome"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Developer Info")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    shadowElevation = 4.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.developer_avatar),
                        contentDescription = "Developer Tech Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(120.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Android App Developer",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Hadiuzzaman Ome",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "CSE65, Daffodil International University",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "App Version v$currentVersion",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Surface(
                    onClick = {
                        clipboard.setText(AnnotatedString("t.me/hadiuzzamanome"))
                        runCatching { uriHandler.openUri(telegramUrl) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Contact (Telegram)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "t.me/hadiuzzamanome",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open Telegram",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isCheckingUpdate,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Checking GitHub...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Check for Updates")
                    }
                }

                if (!updateFeedback.isNullOrBlank()) {
                    Text(
                        text = updateFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateFeedbackIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TextButton(
                    onClick = {
                        runCatching { uriHandler.openUri(AppUpdateChecker.LATEST_RELEASE_WEB_URL) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Manual Download (GitHub)")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun UpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Int?,
    downloadedApkPath: String?,
    downloadError: String?,
    onDownloadUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    var pendingInstallAfterPermission by remember { mutableStateOf(false) }
    var installError by remember { mutableStateOf<String?>(null) }

    fun launchInstall(apkPath: String) {
        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            installError = "Downloaded file was removed. Please download again."
            return
        }
        runCatching {
            context.startActivity(AppUpdateChecker.buildInstallApkIntent(context, apkFile))
        }.onFailure {
            installError = "Unable to open Android package installer."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val apkPath = downloadedApkPath
        if (pendingInstallAfterPermission && apkPath != null) {
            pendingInstallAfterPermission = false
            if (AppUpdateChecker.canRequestPackageInstalls(context)) {
                launchInstall(apkPath)
            } else {
                installError = "Enable \"Allow from this source\" to install the update."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        icon = {
            Icon(
                imageVector = if (downloadedApkPath != null) Icons.Rounded.InstallMobile else Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = if (downloadedApkPath != null) "Ready to Install" else "Update Available",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "v${updateInfo.currentVersion}  ->  v${updateInfo.latestVersion}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = updateInfo.releaseTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = updateInfo.releaseNotes.ifBlank {
                        "A newer release of CGPA Tracker & Planner is available on GitHub."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (downloadProgress != null) {
                            LinearProgressIndicator(
                                progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            text = if (downloadProgress != null) {
                                "Downloading update... $downloadProgress%"
                            } else {
                                "Downloading update..."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (downloadedApkPath != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Download complete. Tap Install Update to finish.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                val activeError = installError ?: downloadError
                if (!activeError.isNullOrBlank()) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                downloadedApkPath != null -> {
                    Button(
                        onClick = {
                            installError = null
                            if (AppUpdateChecker.canRequestPackageInstalls(context)) {
                                launchInstall(downloadedApkPath)
                            } else {
                                pendingInstallAfterPermission = true
                                runCatching {
                                    permissionLauncher.launch(
                                        AppUpdateChecker.buildUnknownSourcesSettingsIntent(context)
                                    )
                                }.onFailure {
                                    pendingInstallAfterPermission = false
                                    installError = "Unable to open install permission settings."
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Install Update")
                    }
                }
                isDownloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Downloading...")
                    }
                }
                updateInfo.apkDownloadUrl != null -> {
                    Button(
                        onClick = {
                            installError = null
                            onDownloadUpdate()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Download Update")
                    }
                }
                else -> {
                    Button(
                        onClick = {
                            runCatching { uriHandler.openUri(updateInfo.releasePageUrl) }
                            onDismiss()
                        }
                    ) {
                        Text("Open Release")
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (updateInfo.apkDownloadUrl != null && !isDownloading) {
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri(updateInfo.releasePageUrl) }
                        }
                    ) {
                        Text("GitHub")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !isDownloading
                ) {
                    Text("Later")
                }
            }
        }
    )
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CourseEditorDialog(
    existingCourse: Course? = null,
    onSave: (Course) -> Unit,
    onDismiss: () -> Unit
) {
    var courseCode by remember { mutableStateOf(existingCourse?.courseCode.orEmpty()) }
    var courseTitle by remember { mutableStateOf(existingCourse?.courseTitle.orEmpty()) }
    var creditText by remember {
        mutableStateOf(
            existingCourse?.let { CgpaCalculator.formatCredit(it.credit) } ?: "3.00"
        )
    }
    var selectedGradeItem by remember {
        mutableStateOf(
            existingCourse?.let {
                UgcGradingScale.findByGrade(it.grade)
                    ?: UgcGradingScale.findNearestByPoint(it.gradePoint)
            } ?: UgcGradingScale.entries.first()
        )
    }
    var gradeDropdownExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingCourse == null) "Add Course" else "Edit Course")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it },
                    label = { Text("Course Code (optional)") },
                    placeholder = { Text("e.g. CSE112") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = courseTitle,
                    onValueChange = {
                        courseTitle = it
                        validationError = null
                    },
                    label = { Text("Course Name / Title *") },
                    placeholder = { Text("e.g. Computer Fundamentals") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creditText,
                    onValueChange = {
                        creditText = it
                        validationError = null
                    },
                    label = { Text("Credit *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("1.00", "1.50", "2.00", "3.00", "4.00").forEach { preset ->
                        FilterChip(
                            selected = creditText == preset,
                            onClick = { creditText = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = gradeDropdownExpanded,
                    onExpandedChange = { gradeDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = "${selectedGradeItem.grade}  (${CgpaCalculator.formatGpa(selectedGradeItem.point)} · ${selectedGradeItem.remarks})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Grade & Point") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = gradeDropdownExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = gradeDropdownExpanded,
                        onDismissRequest = { gradeDropdownExpanded = false }
                    ) {
                        UgcGradingScale.entries.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${item.grade} (${CgpaCalculator.formatGpa(item.point)}) · ${item.marksRange} — ${item.remarks}")
                                },
                                onClick = {
                                    selectedGradeItem = item
                                    gradeDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val title = courseTitle.trim()
                    val credit = creditText.trim().toDoubleOrNull()
                    when {
                        title.isBlank() -> validationError = "Please enter a course title."
                        credit == null || credit <= 0.0 -> validationError = "Enter a valid credit > 0."
                        else -> {
                            onSave(
                                Course(
                                    id = existingCourse?.id ?: UUID.randomUUID().toString(),
                                    courseCode = courseCode.trim().uppercase(),
                                    courseTitle = title,
                                    credit = credit,
                                    grade = selectedGradeItem.grade,
                                    gradePoint = selectedGradeItem.point
                                )
                            )
                        }
                    }
                }
            ) {
                Text(if (existingCourse == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SemesterNameDialog(
    initialName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Semester") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Semester Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotBlank()) {
                        onSave(name.trim())
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ExportTranscriptPdfDialog(
    user: UserProfile,
    defaultSnapshot: DefaultSnapshot?,
    isExporting: Boolean,
    onDownloadPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    val semesters = defaultSnapshot?.semesters.orEmpty()
    if (defaultSnapshot == null || semesters.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "No Default Transcript Saved",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tap \"Save as Default\" on the Tracker tab first to lock your baseline result, then you can download or share it as a PDF transcript."
                )
            },
            confirmButton = {
                Button(onClick = onDismiss) {
                    Text("Got it")
                }
            }
        )
        return
    }

    val summary = remember(semesters) { CgpaCalculator.calculateAcademicSummary(semesters) }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Default Transcript (PDF)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = user.userName.ifBlank { "Student" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ID: ${user.studentId.ifBlank { "N/A" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Default CGPA: ${CgpaCalculator.formatGpa(summary.cgpa)}  •  ${summary.completedSemesters} sem  •  ${CgpaCalculator.formatCredit(summary.totalCredits)} cr",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = onDownloadPdf,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Preparing PDF...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Download PDF")
                    }
                }

                OutlinedButton(
                    onClick = onSharePdf,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Share PDF")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isExporting
            ) {
                Text("Close")
            }
        }
    )
}
