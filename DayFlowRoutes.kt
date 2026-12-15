package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface DayFlowRoute

@Serializable
data object HomeRoute : DayFlowRoute

@Serializable
data object PlannerRoute : DayFlowRoute

@Serializable
data object AssistantRoute : DayFlowRoute

@Serializable
data object HealthRoute : DayFlowRoute

@Serializable
data object ProfileRoute : DayFlowRoute

@Serializable
data object GymRoute : DayFlowRoute

@Serializable
data object FoodScannerRoute : DayFlowRoute

@Serializable
data object GpsTrackerRoute : DayFlowRoute

@Serializable
data object SmartCameraRoute : DayFlowRoute

@Serializable
data object HabitsRoute : DayFlowRoute

@Serializable
data object StatisticsRoute : DayFlowRoute
