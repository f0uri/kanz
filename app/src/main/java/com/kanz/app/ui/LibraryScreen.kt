package com.kanz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kanz.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kanz.app.data.PhotoItem
import com.kanz.app.data.Updater

@Composable
fun LibraryScreen(
    photos: List<PhotoItem>,
    localBytes: Long,
    cloudBytes: Long,
    cloudCount: Int,
    uploadProgress: Pair<Int, Int>?,
    restoreProgress: Pair<Int, Int>?,
    update: Updater.Update?,
    notice: String? = null,
    permissionDenied: Boolean = false,
    onUpload: () -> Unit,
    onRestore: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSystemSettings: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 58.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.library_title), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                GlassSurface(radius = 999.dp) {
                    RtlLine(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text(stringResource(R.string.storage_local), style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                        Text(ltrRun(formatBytes(localBytes)), style = MaterialTheme.typography.bodySmall, color = KanzColors.Text)
                        Text("·", style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                        Text(stringResource(R.string.storage_cloud), style = MaterialTheme.typography.bodySmall, color = KanzColors.TextFaint)
                        Text(ltrRun(formatBytes(cloudBytes)), style = MaterialTheme.typography.bodySmall, color = KanzColors.Text)
                    }
                }
            }
            if (notice != null) {
                Text(
                    notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = KanzColors.Warning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                )
            }
            if (photos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (cloudCount > 0) {
                            RtlLine {
                                Text(ltrRun("$cloudCount"), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                                Text(stringResource(R.string.library_counter_label), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                            }
                        } else if (permissionDenied) {
                            Text(
                                stringResource(R.string.permission_needed),
                                style = MaterialTheme.typography.titleMedium,
                                color = KanzColors.Text,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        } else {
                            Text(
                                stringResource(R.string.library_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = KanzColors.Text,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (cloudCount > 0) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onRestore,
                                enabled = restoreProgress == null,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = KanzColors.Ink,
                    disabledContainerColor = Color(0x59FFFFFF),
                    disabledContentColor = Color(0x990B0B0C),
                ),
                                modifier = Modifier.height(46.dp),
                            ) {
                                Text(
                                    restoreProgress?.let { (done, total) -> ltrRun("$done / $total") } ?: stringResource(R.string.restore_action),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                        if (permissionDenied) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onOpenSystemSettings,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = KanzColors.Ink,
                                ),
                                modifier = Modifier.height(46.dp),
                            ) {
                                Text(
                                    stringResource(R.string.permission_open_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(photos, key = { it.id }) { photo ->
                        Box(
                            Modifier
                                .aspectRatio(0.9f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(KanzColors.GlassBottom)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(photo.uri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = photo.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        if (update != null) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 16.dp, end = 16.dp, top = 52.dp)
                    .fillMaxWidth(),
                radius = 18.dp,
                strong = true,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.update_available, update.version),
                        style = MaterialTheme.typography.titleMedium,
                        color = KanzColors.Text,
                    )
                    Text(
                        stringResource(R.string.update_download),
                        style = MaterialTheme.typography.titleMedium,
                        color = KanzColors.Accent,
                        modifier = Modifier.clickable { onOpenUpdate() },
                    )
                }
            }
        }
        if (uploadProgress != null) {
            val (done, total) = uploadProgress
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
                    .fillMaxWidth(),
                radius = 22.dp,
                strong = true,
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.upload_in_progress, ltrRun("$total")), style = MaterialTheme.typography.titleMedium, color = KanzColors.Text)
                        Text(ltrRun("$done%"), style = MaterialTheme.typography.titleMedium, color = KanzColors.Accent)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(KanzColors.GlassTop.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(if (total == 0) 0f else done.toFloat() / total)
                                .height(5.dp)
                                .background(KanzColors.Accent, RoundedCornerShape(3.dp))
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.upload_encrypting),
                        style = MaterialTheme.typography.bodySmall,
                        color = KanzColors.TextFaint,
                    )
                }
            }
        }
        FloatingNav(
            active = 0,
            onSelect = { index ->
                when (index) {
                    1 -> onUpload()
                    2 -> onOpenSettings()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
            tabs = listOf(
                stringResource(R.string.library_title) to { Icon(Icons.Filled.GridView, contentDescription = null, tint = KanzColors.Text, modifier = Modifier.size(19.dp)) },
                stringResource(R.string.tab_upload) to { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = KanzColors.TextSoft, modifier = Modifier.size(19.dp)) },
                stringResource(R.string.settings_title) to { Icon(Icons.Filled.Settings, contentDescription = null, tint = KanzColors.TextSoft, modifier = Modifier.size(19.dp)) },
            ),
        )
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb)
    return String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0)
}
