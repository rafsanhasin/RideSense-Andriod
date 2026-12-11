package com.example.ridesense.ui.groups

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(viewModel: GroupViewModel, onBack: () -> Unit) {
    var groupName by remember { mutableStateOf("") }
    var invitePhone by remember { mutableStateOf("") }
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadGroups() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riding groups") },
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
                .padding(24.dp)
        ) {
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text("New group name") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { viewModel.createGroup(groupName.trim()); groupName = "" },
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Text("Create Group")
            }

            state.errorMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Divider(modifier = Modifier.padding(vertical = 20.dp))

            Text("Your groups", style = MaterialTheme.typography.titleMedium)
            LazyColumn(modifier = Modifier.padding(top = 8.dp).weight(1f, fill = false)) {
                items(state.groups) { group ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(group.name ?: "", style = MaterialTheme.typography.bodyLarge)
                        }
                        TextButton(onClick = { group.id?.let { viewModel.viewMembers(it) } }) {
                            Text("Members")
                        }
                        TextButton(onClick = { group.id?.let { viewModel.leaveGroup(it) } }) {
                            Text("Leave")
                        }
                    }
                    Divider()
                }
            }

            if (state.selectedGroupId != null) {
                Divider(modifier = Modifier.padding(vertical = 16.dp))
                Text("Invite by phone", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = invitePhone,
                    onValueChange = { invitePhone = it },
                    label = { Text("Phone number") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                Button(
                    onClick = {
                        state.selectedGroupId?.let { viewModel.invite(it, invitePhone.trim()) }
                        invitePhone = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text("Send Invite")
                }

                Text(
                    text = "Members",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp)
                )
                state.selectedGroupMembers.forEach { member ->
                    Text(
                        "${member.fullName ?: member.phone ?: "Unknown"} — ${member.status ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}
