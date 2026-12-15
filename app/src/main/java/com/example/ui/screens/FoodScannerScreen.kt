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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ai.FoodAnalysisResult
import com.example.data.model.FoodLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CameraXAndPickerBox
import com.example.ui.components.DayFlowCard
import com.example.ui.components.DayFlowTopBar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.ScannerViewModel

@Composable
fun FoodScannerScreen(
    mainViewModel: MainViewModel,
    scannerViewModel: ScannerViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val foodLogsState by mainViewModel.foodLogs.collectAsStateWithLifecycle()
    val foodLogs = (foodLogsState as? UiState.Success)?.data.orEmpty()
    val scanState by scannerViewModel.foodState.collectAsStateWithLifecycle()

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var portionSize by remember { mutableStateOf("Medium serving (1x)") }
    var confirmedFoodName by remember { mutableStateOf("") }

    LaunchedEffect(scanState) {
        if (scanState is UiState.Success) {
            confirmedFoodName = (scanState as UiState.Success<FoodAnalysisResult>).data.foodName
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DayFlowTopBar(title = strings.foodScannerTitle, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DisclaimerBanner(text = strings.nutritionEstimateNote)
            }

            item {
                if (capturedBitmap == null) {
                    Image(
                        painter = painterResource(R.drawable.img_nutrition_scan),
                        contentDescription = "Food scanner illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Spacer(Modifier.height(12.dp))
                }

                CameraXAndPickerBox(
                    rationaleText = "Camera access lets you take a photo of your meal for AI nutrition estimates. Photos are only analyzed when you capture or select one.",
                    onBitmapReady = { bmp ->
                        capturedBitmap = bmp
                        scannerViewModel.analyzeFood(bmp, portionSize, profile.language)
                    }
                )
            }

            if (capturedBitmap != null) {
                item {
                    DayFlowCard {
                        Text("Selected Meal & Portion", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Image(
                            bitmap = capturedBitmap!!.asImageBitmap(),
                            contentDescription = "Captured meal photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Confirm Portion Size:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Small (0.7x)", "Medium serving (1x)", "Large (1.5x)", "Sharing bowl (2x)").forEach { option ->
                                FilterChip(
                                    selected = portionSize == option,
                                    onClick = { portionSize = option },
                                    label = { Text(option) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = portionSize,
                            onValueChange = { portionSize = it },
                            label = { Text("Custom portion (e.g. 250g, 2 cups)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                capturedBitmap?.let { bmp ->
                                    scannerViewModel.analyzeFood(bmp, portionSize, profile.language)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Re-estimate with Portion Size")
                        }
                    }
                }
            }

            when (val st = scanState) {
                is UiState.Loading -> {
                    item {
                        DayFlowCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Analyzing meal ingredients and nutrition estimates...")
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = st.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val result = st.data
                    item {
                        DayFlowCard {
                            Text(
                                text = "Estimated Nutrition Report",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Please confirm or edit the identified food name and portion below before saving.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = confirmedFoodName,
                                onValueChange = { confirmedFoodName = it },
                                label = { Text("Confirm Identified Food") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_food_name_input")
                            )

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MacroTile("Calories", "${result.estimatedCalories}", "kcal", Modifier.weight(1f))
                                MacroTile("Protein", "${result.estimatedProteinG}", "g", Modifier.weight(1f))
                                MacroTile("Carbs", "${result.estimatedCarbsG}", "g", Modifier.weight(1f))
                                MacroTile("Fats", "${result.estimatedFatsG}", "g", Modifier.weight(1f))
                            }

                            if (result.ingredients.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Text("Recognizable Ingredients", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    result.ingredients.forEach { ing ->
                                        AssistChip(onClick = {}, label = { Text(ing) })
                                    }
                                }
                            }

                            if (result.notableNutrients.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Notable Nutrients", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = result.notableNutrients.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Text("General Nutritional Benefits", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = result.benefits,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(8.dp))
                            Text("Balanced Meal Suggestion", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = result.mealSuggestion,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Disclaimer: Nutritional figures are approximate visual estimates only, not laboratory measurements or medical advice.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    mainViewModel.saveFoodLog(
                                        FoodLog(
                                            foodName = confirmedFoodName.ifBlank { result.foodName },
                                            confirmedByUser = true,
                                            portionSize = portionSize.ifBlank { "1 serving" },
                                            ingredients = result.ingredients,
                                            estimatedCalories = result.estimatedCalories.toLong(),
                                            estimatedProteinG = result.estimatedProteinG.toLong(),
                                            estimatedCarbsG = result.estimatedCarbsG.toLong(),
                                            estimatedFatsG = result.estimatedFatsG.toLong(),
                                            notableNutrients = result.notableNutrients,
                                            benefits = result.benefits,
                                            mealSuggestion = result.mealSuggestion,
                                            dateKey = todayDateKey()
                                        )
                                    )
                                    scannerViewModel.clearFoodAnalysis()
                                    capturedBitmap = null
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_food_log_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Confirm & Save to Food History")
                            }
                        }
                    }
                }
                null -> Unit
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Saved Food History (${foodLogs.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (foodLogs.isEmpty()) {
                item {
                    DayFlowCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "No saved meals yet. Scan a dish or pick a photo above to begin.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else {
                items(foodLogs, key = { it.id }) { log ->
                    DayFlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.foodName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${log.portionSize} • ${log.dateKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "~${log.estimatedCalories} kcal | P ${log.estimatedProteinG}g • C ${log.estimatedCarbsG}g • F ${log.estimatedFatsG}g",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { mainViewModel.deleteFoodLog(log.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete food log")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroTile(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$label ($unit)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
