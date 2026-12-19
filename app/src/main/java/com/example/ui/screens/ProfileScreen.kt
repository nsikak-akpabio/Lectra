package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GradePublication
import com.example.data.model.LecturerProfile
import com.example.ui.state.UiState
import com.example.ui.theme.EmeraldSuccess

@Composable
fun ProfileScreen(
  profileState: UiState<LecturerProfile?>,
  publicationsState: UiState<List<GradePublication>>,
  userEmail: String?,
  onSaveProfile: (displayName: String, title: String, department: String, institution: String) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier
) {
  val profile = (profileState as? UiState.Success)?.data
  val publications = (publicationsState as? UiState.Success)?.data ?: emptyList()

  var title by remember { mutableStateOf(profile?.title ?: "Dr.") }
  var displayName by remember { mutableStateOf(profile?.displayName ?: "") }
  var department by remember { mutableStateOf(profile?.department ?: "") }
  var institution by remember { mutableStateOf(profile?.institution ?: "") }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(profile) {
    if (profile != null) {
      title = profile.title
      displayName = profile.displayName
      department = profile.department
      institution = profile.institution
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.size(56.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.AccountCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(34.dp)
                )
              }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "${title.trim()} ${displayName.ifBlank { "University Lecturer" }}".trim(),
                style = MaterialTheme.typography.titleLarge
              )
              if (!userEmail.isNullOrBlank()) {
                Text(
                  text = userEmail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Text(
                text = "${publications.size} published grade sheets",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldSuccess
              )
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text("Faculty Credentials", style = MaterialTheme.typography.titleMedium)

            Text("Academic Title", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf("Dr.", "Prof.", "Assoc. Prof.", "Mr.", "Ms.")) { preset ->
                FilterChip(
                  selected = title == preset,
                  onClick = { title = preset },
                  label = { Text(preset) }
                )
              }
            }

            OutlinedTextField(
              value = displayName,
              onValueChange = { displayName = it },
              label = { Text("Full Name") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_name_input")
            )
            OutlinedTextField(
              value = department,
              onValueChange = { department = it },
              label = { Text("Department") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_department_input")
            )
            OutlinedTextField(
              value = institution,
              onValueChange = { institution = it },
              label = { Text("University / Institution") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_institution_input")
            )

            if (validationError != null) {
              Text(
                text = validationError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
              )
            }

            Button(
              onClick = {
                when {
                  displayName.trim().isEmpty() -> validationError = "Full name is required."
                  department.trim().isEmpty() -> validationError = "Department is required."
                  institution.trim().isEmpty() -> validationError = "Institution is required."
                  else -> {
                    validationError = null
                    onSaveProfile(displayName.trim(), title.trim(), department.trim(), institution.trim())
                  }
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("save_profile_button")
            ) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(8.dp))
              Text("Save Faculty Profile")
            }
          }
        }
      }

      if (publications.isNotEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldSuccess)
                Text("Recent Publications", style = MaterialTheme.typography.titleMedium)
              }
              publications.take(5).forEach { pub ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text("${pub.courseCode} (${pub.publicationRef})", style = MaterialTheme.typography.labelMedium)
                  Text("${pub.studentCount} students • ${pub.passRate}% pass", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }

      item {
        OutlinedButton(
          onClick = onSignOut,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("sign_out_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(8.dp))
          Text(stringResource(R.string.action_sign_out))
        }
      }
    }
  }
}
