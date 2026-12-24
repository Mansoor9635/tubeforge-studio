package com.tubeforge.studio.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.WhatsAppStatusItem
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.components.bounceClick
import com.tubeforge.studio.ui.theme.StudioAccent
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioCard
import com.tubeforge.studio.ui.theme.StudioInput
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioWhatsApp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusSaverScreen(
    state: TubeForgeUiState,
    buildFolderPickerIntent: (Boolean) -> android.content.Intent,
    onFolderGranted: (Uri) -> Unit,
    onToggleBusiness: (Boolean) -> Unit,
    onFilterChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadVideoThumb: suspend (WhatsAppStatusItem) -> Bitmap?,
    onSaveStatus: (WhatsAppStatusItem) -> Unit,
    onShareStatus: (WhatsAppStatusItem) -> Unit,
    onConvertStatus: (WhatsAppStatusItem) -> Unit,
) {
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let(onFolderGranted)
        }
    }

    val filtered = remember(state.waStatuses, state.waFilter) {
        when (state.waFilter) {
            "photo" -> state.waStatuses.filter { !it.isVideo }
            "video" -> state.waStatuses.filter { it.isVideo }
            else -> state.waStatuses
        }
    }
    val rows = remember(filtered) { filtered.chunked(2) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioWhatsApp.copy(alpha = 0.42f)),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "WhatsApp Status Saver",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "View, save, share, or convert viewed photos & videos from your phone's .Statuses folder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioMuted,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = if (state.waIsBusiness) "WA Biz" else "WhatsApp",
                            tint = StudioWhatsApp,
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.waIsBusiness,
                            onClick = { onToggleBusiness(false) },
                            label = { Text("WhatsApp") },
                        )
                        FilterChip(
                            selected = state.waIsBusiness,
                            onClick = { onToggleBusiness(true) },
                            label = { Text("WA Business") },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { folderLauncher.launch(buildFolderPickerIntent(state.waIsBusiness)) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioWhatsApp,
                                contentColor = Color(0xFF042014),
                            ),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.waHasPermission) "Change Folder" else "Grant Access")
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            enabled = !state.isLoadingWaStatuses,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(46.dp),
                        ) {
                            if (state.isLoadingWaStatuses) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh statuses")
                            }
                        }
                    }

                    if (!state.waHasPermission) {
                        Text(
                            "Tip: View a status inside WhatsApp first, then tap Grant Access and select Android/media/com.whatsapp/WhatsApp/Media/.Statuses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioMuted,
                        )
                    }
                }
            }
        }

        if (state.waHasPermission) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to "All (${state.waStatuses.size})",
                        "photo" to "Photos (${state.waStatuses.count { !it.isVideo }})",
                        "video" to "Videos (${state.waStatuses.count { it.isVideo }})",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = state.waFilter == key,
                            onClick = { onFilterChange(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        if (state.waHasPermission && rows.isEmpty() && !state.isLoadingWaStatuses) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = StudioInput),
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Text(
                        "No statuses found here yet. Open WhatsApp and view a photo or video status, then tap Refresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(rows, key = { pair -> pair.joinToString("|") { it.id } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { item ->
                        StatusGridCard(
                            item = item,
                            onLoadVideoThumb = onLoadVideoThumb,
                            onSave = { onSaveStatus(item) },
                            onShare = { onShareStatus(item) },
                            onConvert = { onConvertStatus(item) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(112.dp)) }
    }
}

@Composable
private fun StatusGridCard(
    item: WhatsAppStatusItem,
    onLoadVideoThumb: suspend (WhatsAppStatusItem) -> Bitmap?,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var videoThumb by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.id) {
        if (item.isVideo) {
            videoThumb = onLoadVideoThumb(item)
        }
    }

    Card(
        modifier = modifier.bounceClick { onSave() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = StudioInput),
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.85f)
                    .background(Color(0xFF070B18)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.isVideo) {
                    if (videoThumb != null) {
                        Image(
                            bitmap = videoThumb!!.asImageBitmap(),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xBB050713)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Video status",
                            tint = Color.White,
                        )
                    }
                } else {
                    AsyncImage(
                        model = Uri.parse(item.uriString),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xCC050713))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        if (item.isVideo) "VIDEO" else "PHOTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isVideo) StudioAccent else StudioWhatsApp,
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onSave, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save status", tint = StudioWhatsApp)
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share status", tint = StudioAccent)
                    }
                    if (item.isVideo) {
                        IconButton(onClick = onConvert, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Transform, contentDescription = "Convert status", tint = Color(0xFFC084FC))
                        }
                    }
                }
            }
        }
    }
}
