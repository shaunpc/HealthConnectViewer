/*
 * Copyright 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.example.healthconnect.codelab.presentation.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.ScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import com.example.healthconnect.codelab.data.HealthConnectManager
import com.example.healthconnect.codelab.presentation.screen.WelcomeScreen
import com.example.healthconnect.codelab.presentation.screen.activecalories.ActiveCaloriesScreen
import com.example.healthconnect.codelab.presentation.screen.activecalories.ActiveCaloriesViewModel
import com.example.healthconnect.codelab.presentation.screen.activecalories.ActiveCaloriesViewModelFactory
import com.example.healthconnect.codelab.presentation.screen.distancesession.DistanceScreen
import com.example.healthconnect.codelab.presentation.screen.distancesession.DistanceViewModel
import com.example.healthconnect.codelab.presentation.screen.distancesession.DistanceViewModelFactory
import com.example.healthconnect.codelab.presentation.screen.privacypolicy.PrivacyPolicyScreen
import com.example.healthconnect.codelab.presentation.screen.sleepsession.SleepSessionScreen
import com.example.healthconnect.codelab.presentation.screen.sleepsession.SleepSessionViewModel
import com.example.healthconnect.codelab.presentation.screen.sleepsession.SleepSessionViewModelFactory
import com.example.healthconnect.codelab.presentation.screen.stepssession.StepsScreen
import com.example.healthconnect.codelab.presentation.screen.stepssession.StepsViewModel
import com.example.healthconnect.codelab.presentation.screen.stepssession.StepsViewModelFactory
import com.example.healthconnect.codelab.presentation.screen.vitals.VitalsScreen
import com.example.healthconnect.codelab.presentation.screen.vitals.VitalsViewModel
import com.example.healthconnect.codelab.presentation.screen.vitals.VitalsViewModelFactory
import com.example.healthconnect.codelab.showExceptionSnackbar
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord

/**
 * Provides the navigation in the app.
 */
@Composable
fun HealthConnectNavigation(
  navController: NavHostController,
  healthConnectManager: HealthConnectManager,
  scaffoldState: ScaffoldState,
) {
  val scope = rememberCoroutineScope()
  NavHost(navController = navController, startDestination = Screen.WelcomeScreen.route) {
    val availability by healthConnectManager.availability
    composable(Screen.WelcomeScreen.route) {
      WelcomeScreen(
        healthConnectAvailability = availability,
        onResumeAvailabilityCheck = {
          healthConnectManager.checkAvailability()
        }
      )
    }
    composable(
      route = Screen.PrivacyPolicy.route,
      deepLinks = listOf(
        navDeepLink {
          action = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
        }
      )
    ) {
      PrivacyPolicyScreen()
    }
    composable(Screen.SleepSessions.route) {
      val viewModel: SleepSessionViewModel = viewModel(
        factory = SleepSessionViewModelFactory(
          healthConnectManager = healthConnectManager
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val sessionsList by viewModel.sessionsList
      val sleepDetails by viewModel.sleepDetails
      val permissions = viewModel.permissions
      val permissionsLauncher =
        rememberLauncherForActivityResult(viewModel.permissionsLauncher) {
          // No-op here as SleepSessionScreen handles reloading via its onPermissionsResult
        }
      SleepSessionScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        sessionsList = sessionsList,
        sleepDetails = sleepDetails,
        uiState = viewModel.uiState,
        onError = { exception ->
          showExceptionSnackbar(scaffoldState, scope, exception)
        },
        onPermissionsResult = { start, end ->
          viewModel.initialLoad(start, end)
        },
        onPermissionsLaunch = { values ->
          permissionsLauncher.launch(values)
        }
      )
    }
    composable(Screen.StepsSessions.route) {
      val viewModel: StepsViewModel = viewModel(
        factory = StepsViewModelFactory(
          healthConnectManager = healthConnectManager
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val sessionsList by viewModel.sessionsList
      val stepsDetails by viewModel.stepsDetails
      val permissions = viewModel.permissions
      val permissionsLauncher =
        rememberLauncherForActivityResult(viewModel.permissionsLauncher) {
        }
      StepsScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        sessionsList = sessionsList,
        stepsDetails = stepsDetails,
        uiState = viewModel.uiState,
        onError = { exception ->
          showExceptionSnackbar(scaffoldState, scope, exception)
        },
        onPermissionsResult = { start, end ->
          viewModel.initialLoad(start, end)
        },
        onPermissionsLaunch = { values ->
          permissionsLauncher.launch(values)
        }
      )
    }
    composable(Screen.DistanceSessions.route) {
      val viewModel: DistanceViewModel = viewModel(
        factory = DistanceViewModelFactory(
          healthConnectManager = healthConnectManager
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val sessionsList by viewModel.sessionsList
      val distanceDetails by viewModel.distanceDetails
      val permissions = viewModel.permissions
      val permissionsLauncher =
        rememberLauncherForActivityResult(viewModel.permissionsLauncher) {
        }
      DistanceScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        sessionsList = sessionsList,
        distanceDetails = distanceDetails,
        uiState = viewModel.uiState,
        onError = { exception ->
          showExceptionSnackbar(scaffoldState, scope, exception)
        },
        onPermissionsResult = { start, end ->
          viewModel.initialLoad(start, end)
        },
        onPermissionsLaunch = { values ->
          permissionsLauncher.launch(values)
        }
      )
    }
    composable(Screen.ActiveCaloriesSessions.route) {
      val viewModel: ActiveCaloriesViewModel = viewModel(
        factory = ActiveCaloriesViewModelFactory(
          healthConnectManager = healthConnectManager
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val sessionsList by viewModel.sessionsList
      val caloriesDetails by viewModel.caloriesDetails
      val permissions = viewModel.permissions
      val permissionsLauncher =
        rememberLauncherForActivityResult(viewModel.permissionsLauncher) {
        }
      ActiveCaloriesScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        sessionsList = sessionsList,
        caloriesDetails = caloriesDetails,
        uiState = viewModel.uiState,
        onError = { exception ->
          showExceptionSnackbar(scaffoldState, scope, exception)
        },
        onPermissionsResult = { start, end ->
          viewModel.initialLoad(start, end)
        },
        onPermissionsLaunch = { values ->
          permissionsLauncher.launch(values)
        }
      )
    }
    composable(Screen.RestingHeartRate.route) {
      val viewModel: VitalsViewModel<RestingHeartRateRecord> = viewModel(
        factory = VitalsViewModelFactory(
          healthConnectManager = healthConnectManager,
          recordType = RestingHeartRateRecord::class,
          readFunction = healthConnectManager::readRestingHeartRate
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val vitalsList by viewModel.vitalsList
      val permissions = viewModel.permissions
      val permissionsLauncher = rememberLauncherForActivityResult(viewModel.permissionsLauncher) { }
      VitalsScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        vitalsList = vitalsList,
        uiState = viewModel.uiState,
        onError = { exception -> showExceptionSnackbar(scaffoldState, scope, exception) },
        onPermissionsResult = { start, end -> viewModel.initialLoad(start, end) },
        onPermissionsLaunch = { values -> permissionsLauncher.launch(values) }
      )
    }
    composable(Screen.HeartRate.route) {
      val viewModel: VitalsViewModel<HeartRateRecord> = viewModel(
        factory = VitalsViewModelFactory(
          healthConnectManager = healthConnectManager,
          recordType = HeartRateRecord::class,
          readFunction = healthConnectManager::readHeartRate
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val vitalsList by viewModel.vitalsList
      val permissions = viewModel.permissions
      val permissionsLauncher = rememberLauncherForActivityResult(viewModel.permissionsLauncher) { }
      VitalsScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        vitalsList = vitalsList,
        uiState = viewModel.uiState,
        onError = { exception -> showExceptionSnackbar(scaffoldState, scope, exception) },
        onPermissionsResult = { start, end -> viewModel.initialLoad(start, end) },
        onPermissionsLaunch = { values -> permissionsLauncher.launch(values) }
      )
    }
    composable(Screen.RespiratoryRate.route) {
      val viewModel: VitalsViewModel<RespiratoryRateRecord> = viewModel(
        factory = VitalsViewModelFactory(
          healthConnectManager = healthConnectManager,
          recordType = RespiratoryRateRecord::class,
          readFunction = healthConnectManager::readRespiratoryRate
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val vitalsList by viewModel.vitalsList
      val permissions = viewModel.permissions
      val permissionsLauncher = rememberLauncherForActivityResult(viewModel.permissionsLauncher) { }
      VitalsScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        vitalsList = vitalsList,
        uiState = viewModel.uiState,
        onError = { exception -> showExceptionSnackbar(scaffoldState, scope, exception) },
        onPermissionsResult = { start, end -> viewModel.initialLoad(start, end) },
        onPermissionsLaunch = { values -> permissionsLauncher.launch(values) }
      )
    }
    composable(Screen.HeartRateVariability.route) {
      val viewModel: VitalsViewModel<HeartRateVariabilityRmssdRecord> = viewModel(
        factory = VitalsViewModelFactory(
          healthConnectManager = healthConnectManager,
          recordType = HeartRateVariabilityRmssdRecord::class,
          readFunction = healthConnectManager::readHeartRateVariability
        )
      )
      val permissionsGranted by viewModel.permissionsGranted
      val vitalsList by viewModel.vitalsList
      val permissions = viewModel.permissions
      val permissionsLauncher = rememberLauncherForActivityResult(viewModel.permissionsLauncher) { }
      VitalsScreen(
        permissionsGranted = permissionsGranted,
        permissions = permissions,
        vitalsList = vitalsList,
        uiState = viewModel.uiState,
        onError = { exception -> showExceptionSnackbar(scaffoldState, scope, exception) },
        onPermissionsResult = { start, end -> viewModel.initialLoad(start, end) },
        onPermissionsLaunch = { values -> permissionsLauncher.launch(values) }
      )
    }
  }
}
