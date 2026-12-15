package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.SmartCameraScanResult
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CameraXAndPickerBox
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.theme.BrandPurple
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.ScannerViewModel

@Composable
fun SmartCameraScreen(
    mainViewModel: MainViewModel,
    scannerViewModel: ScannerViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val docsState by mainViewModel.scannedDocs.collectAsStateWithLifecycle()
    val docs = (docsState as? UiState.Success)?.data.orEmpty()
    val scanState by scannerViewModel.smartScanState.collectAsStateWithLifecycle()

    var scanMode by remember { mutableStateOf("DOCUMENT_OCR") }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var docTitle by remember { mutableStateOf("") }
    var docCategory by remember { mutableStateOf("STUDY") }
    var extractedText by remember { mutableStateOf("") }
    var aiSummary by remember { mutableStateOf("") }
    var selectedFolderFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(scanState) {
        if (scanState is UiState.Success) {
            val res = (scanState as UiState.Success<SmartCameraScanResult>).data
            docTitle = res.title
            docCategory = res.category
            extractedText = res.extractedText
            aiSummary = res.aiSummary
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.smartCameraTitle, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = scanMode == "DOCUMENT_OCR",
                        onClick = { scanMode = "DOCUMENT_OCR" },
                        leadingIcon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Document OCR") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = scanMode == "IMAGE_RECOGNITION",
                        onClick = { scanMode = "IMAGE_RECOGNITION" },
                        leadingIcon = { Icon(Icons.Rounded.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Image Recognition") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                CameraXAndPickerBox(
                    rationaleText = "Camera permission is used only when scanning documents, study notes, or recognizing objects inside Smart Camera.",
                    onBitmapReady = { bmp ->
                        capturedBitmap = bmp
                        scannerViewModel.analyzeSmartCamera(bmp, scanMode, profile.language)
                    }
                )
            }

            if (capturedBitmap != null) {
                item {
                    Image(
                        bitmap = capturedBitmap!!.asImageBitmap(),
                        contentDescription = "Captured scan preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            when (val st = scanState) {
                is UiState.Loading -> {
                    item {
                        DayFlowCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Processing scan with Gemini Vision...")
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(st.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        DayFlowCard {
                            Text("Review & Organize Scan", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = docTitle,
                                onValueChange = { docTitle = it },
                                label = { Text("Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Folder", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("STUDY", "HEALTH", "RECEIPT", "PERSONAL", "RECOGNITION").forEach { cat ->
                                    FilterChip(
                                        selected = docCategory == cat,
                                        onClick = { docCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = aiSummary,
                                onValueChange = { aiSummary = it },
                                label = { Text("AI Summary") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = extractedText,
                                onValueChange = { extractedText = it },
                                label = { Text("Extracted OCR Text / Details") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    mainViewModel.saveScannedDoc(docTitle, docCategory, extractedText, aiSummary)
                                    scannerViewModel.clearSmartScan()
                                    capturedBitmap = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_scanned_doc_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Document & Notes")
                            }
                        }
                    }
                }
                null -> Unit
            }

            item {
                Text("Saved Documents & Notes", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL", "STUDY", "HEALTH", "RECEIPT", "PERSONAL", "RECOGNITION").forEach { f ->
                        FilterChip(
                            selected = selectedFolderFilter == f,
                            onClick = { selectedFolderFilter = f },
                            label = { Text(f) }
                        )
                    }
                }
            }

            val filtered = if (selectedFolderFilter == "ALL") docs else docs.filter { it.category == selectedFolderFilter }
            if (filtered.isEmpty()) {
                item {
                    DayFlowCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                        Text(
                            text = "No scanned documents in this folder yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { doc ->
                    DayFlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${doc.category} • ${doc.dateKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { mainViewModel.deleteScannedDoc(doc.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete document")
                            }
                        }
                        if (doc.aiSummary.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(doc.aiSummary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (doc.extractedText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = doc.extractedText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    maxLines = 5
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
