package com.example.ridesense.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ridesense.ui.components.DateOfBirthField
import com.example.ridesense.ui.components.GenderDropdownField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadProfile() }

    // Keyed on state.user: whenever a fetch/save produces a new user object,
    // the editable fields re-sync to what the server has.
    var motorcycleModel by remember(state.user) { mutableStateOf(state.user?.motorcycleModel.orEmpty()) }
    var gender by remember(state.user) { mutableStateOf(state.user?.gender.orEmpty()) }
    var dateOfBirth by remember(state.user) { mutableStateOf(state.user?.dateOfBirth.orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            if (state.isLoading && state.user == null) {
                CircularProgressIndicator()
            } else {
                Text(state.user?.fullName ?: "", style = MaterialTheme.typography.headlineSmall)
                Text(
                    state.user?.email ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 20.dp)
                )

                // Read-only: shown for reference, never editable and never sent on update.
                OutlinedTextField(
                    value = state.user?.phone.orEmpty(),
                    onValueChange = {},
                    enabled = false,
                    label = { Text("Phone") },
                    supportingText = { Text("Phone number can't be changed") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = motorcycleModel,
                    onValueChange = { motorcycleModel = it },
                    label = { Text("Motorcycle model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
                GenderDropdownField(
                    selectedKey = gender,
                    onSelected = { gender = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
                DateOfBirthField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )

                state.errorMessage?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                if (state.saveSuccess) {
                    Text(
                        text = "Profile updated",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Button(
                    onClick = { viewModel.updateProfile(motorcycleModel, gender, dateOfBirth) },
                    enabled = !state.isLoading && !isLoggingOut,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Changes")
                }

                Divider(modifier = Modifier.padding(vertical = 24.dp))

                OutlinedButton(
                    onClick = onLogout,
                    enabled = !isLoggingOut,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                    } else {
                        Text("Log Out")
                    }
                }
            }
        }
    }
}
