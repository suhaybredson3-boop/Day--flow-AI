package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.DayFlowAiRepository
import com.example.data.ai.FoodAnalysisResult
import com.example.data.ai.SmartCameraScanResult
import com.example.data.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ScannerViewModel(
    private val aiRepository: DayFlowAiRepository = DayFlowAiRepository()
) : ViewModel() {

    private val _foodState = MutableStateFlow<UiState<FoodAnalysisResult>?>(null)
    val foodState: StateFlow<UiState<FoodAnalysisResult>?> = _foodState.asStateFlow()

    private val _smartScanState = MutableStateFlow<UiState<SmartCameraScanResult>?>(null)
    val smartScanState: StateFlow<UiState<SmartCameraScanResult>?> = _smartScanState.asStateFlow()

    fun analyzeFood(bitmap: Bitmap, portionDescription: String, languageCode: String) {
        _foodState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiRepository.analyzeFoodImage(bitmap, portionDescription, languageCode)
                _foodState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Food scan timed out", e)
                _foodState.value = UiState.Error("Food analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Food analysis failed", e)
                _foodState.value = UiState.Error(e.localizedMessage ?: "Could not analyze food image.")
            }
        }
    }

    fun clearFoodAnalysis() {
        _foodState.value = null
    }

    fun analyzeSmartCamera(bitmap: Bitmap, scanMode: String, languageCode: String) {
        _smartScanState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiRepository.analyzeSmartCameraImage(bitmap, scanMode, languageCode)
                _smartScanState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart camera scan timed out", e)
                _smartScanState.value = UiState.Error("Image scan timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart camera scan failed", e)
                _smartScanState.value = UiState.Error(e.localizedMessage ?: "Failed to process image.")
            }
        }
    }

    fun clearSmartScan() {
        _smartScanState.value = null
    }

    private companion object {
        const val TAG = "ScannerVM"
    }
}
