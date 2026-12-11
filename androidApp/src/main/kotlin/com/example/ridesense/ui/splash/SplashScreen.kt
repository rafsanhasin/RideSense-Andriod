package com.example.ridesense.ui.splash

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.AuthRepository
import com.example.ridesense.data.EmergencyContactRepository
import com.example.ridesense.data.TokenManager
import com.example.ridesense.ui.trip.TripViewModel

@Composable
fun SplashScreen(
    tokenManager: TokenManager,
    repository: AuthRepository,
    contactRepository: EmergencyContactRepository,
    tripViewModel: TripViewModel,
    onNeedsAuth: () -> Unit,
    onNeedsPermissions: () -> Unit,
    onNeedsProfileCompletion: () -> Unit,
    onNeedsEmergencyContacts: () -> Unit,
    onTripInProgress: () -> Unit,
    onReady: () -> Unit,
    hasAllPermissions: () -> Boolean
) {
    LaunchedEffect(Unit) {
        if (!tokenManager.isLoggedIn()) {
            onNeedsAuth()
            return@LaunchedEffect
        }
        if (!hasAllPermissions()) {
            onNeedsPermissions()
            return@LaunchedEffect
        }
        // Checked before profile/contacts: if a trip's already running, get the rider back
        // into it immediately rather than making them wait on unrelated checks first.
        if (tripViewModel.resumeIfActive()) {
            onTripInProgress()
            return@LaunchedEffect
        }
        when (val result = repository.fetchProfile()) {
            is ApiResult.Success -> {
                if (!result.data.isProfileComplete()) {
                    onNeedsProfileCompletion()
                    return@LaunchedEffect
                }
                when (val contacts = contactRepository.list()) {
                    is ApiResult.Success -> {
                        if (contacts.data.isEmpty()) onNeedsEmergencyContacts() else onReady()
                    }
                    // Couldn't verify (network/server hiccup): don't trap an already-onboarded
                    // rider on the setup screen. Contacts stay editable from the Home menu.
                    is ApiResult.Error -> onReady()
                }
            }
            is ApiResult.Error -> onNeedsAuth() // token likely invalid/expired
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
    }
}
