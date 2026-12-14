package com.example.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.StoreProfileEntity
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreSetupScreen(
    existingProfile: StoreProfileEntity?,
    defaultEmail: String,
    language: AppLanguage,
    isEditMode: Boolean,
    onBack: (() -> Unit)?,
    onSignOut: () -> Unit,
    onSave: (
        storeName: String,
        storeType: String,
        phone: String,
        email: String,
        address: String,
        stateName: String,
        gstin: String,
        upiId: String
    ) -> Unit
) {
    val strings = BilingualStrings.of(language)
    var storeName by remember(existingProfile) { mutableStateOf(existingProfile?.storeName ?: "") }
    var storeType by remember(existingProfile) { mutableStateOf(existingProfile?.storeType ?: "KIRANA") }
    var phone by remember(existingProfile) { mutableStateOf(existingProfile?.phone ?: "") }
    var email by remember(existingProfile) { mutableStateOf(existingProfile?.email?.ifBlank { defaultEmail } ?: defaultEmail) }
    var address by remember(existingProfile) { mutableStateOf(existingProfile?.address ?: "") }
    var stateName by remember(existingProfile) { mutableStateOf(existingProfile?.stateName ?: "Maharashtra") }
    var gstin by remember(existingProfile) { mutableStateOf(existingProfile?.gstin ?: "") }
    var upiId by remember(existingProfile) { mutableStateOf(existingProfile?.upiId ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val storeTypes = listOf(
        "KIRANA" to (if (language == AppLanguage.EN) "Kirana / Grocery" else "किराना"),
        "COSMETICS" to (if (language == AppLanguage.EN) "Cosmetics" else "कॉस्मेटिक्स"),
        "MEDICAL" to (if (language == AppLanguage.EN) "Medical / Pharmacy" else "मेडिकल"),
        "GENERAL" to (if (language == AppLanguage.EN) "General Store" else "जनरल स्टोर")
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = if (isEditMode) strings.storeSettings else strings.storeSetupTitle,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        Icon(
                            Icons.Rounded.Storefront,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Text(
                    text = strings.storeSetupSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it; validationError = null },
                    label = { Text("${strings.storeName} *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_name_input")
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = strings.storeType,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    storeTypes.forEach { (code, label) ->
                        FilterChip(
                            selected = storeType == code,
                            onClick = { storeType = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(15) },
                        label = { Text(strings.phone) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stateName,
                        onValueChange = { stateName = it },
                        label = { Text(strings.stateName) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(strings.email) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.address) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase().take(15) },
                    label = { Text(strings.gstinOptional) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                val isUpiMalformed = upiId.isNotBlank() && !MoneyUtils.isValidUpiVpa(upiId)
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.replace(" ", "") },
                    label = { Text(strings.upiId) },
                    placeholder = { Text("yourstore@okicici") },
                    isError = isUpiMalformed,
                    supportingText = if (isUpiMalformed) {
                        { Text(strings.invalidVpaError) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_upi_input")
                )

                if (existingProfile != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Device Invoice Prefix: INV-${existingProfile.deviceCode}-YYYYMMDD-0001",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (validationError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        if (storeName.isBlank()) {
                            validationError = if (language == AppLanguage.EN) {
                                "Please enter your store name"
                            } else {
                                "कृपया दुकान का नाम दर्ज करें"
                            }
                            return@Button
                        }
                        onSave(storeName, storeType, phone, email, address, stateName, gstin, upiId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_store_button")
                ) {
                    Text(
                        text = strings.saveAndContinue,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isEditMode) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sign_out_button")
                    ) {
                        Text(strings.signOut, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
