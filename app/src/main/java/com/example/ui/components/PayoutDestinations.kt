package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PayoutDestinationEntity
import com.example.data.model.PayoutDestinationType
import com.example.data.model.PayoutDestinationValidator
import com.example.ui.theme.NavyDark
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusPaid

private fun destinationTypeIcon(type: PayoutDestinationType): ImageVector = when (type) {
    PayoutDestinationType.SEPA_BANK -> Icons.Default.AccountBalance
    PayoutDestinationType.SWIFT_INTERNATIONAL -> Icons.Default.Language
    PayoutDestinationType.STRIPE_CONNECT -> Icons.Default.CreditCard
    PayoutDestinationType.PAYPAL -> Icons.Default.Payments
}

private fun destinationTypeColor(type: PayoutDestinationType): Color = when (type) {
    PayoutDestinationType.SWIFT_INTERNATIONAL -> NavyDark
    else -> OceanBlue
}

@Composable
private fun DefaultDestinationChip() {
    Surface(
        color = OceanBlue.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(11.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Default", color = OceanBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * The merchant's saved payout destinations.
 *
 * Destinations are entered once (see [PayoutDestinationEditorDialog]) and
 * after that every payout is just: tap a destination, enter an amount,
 * send. The default destination is always listed first and pre-selected
 * in the payout checkout.
 */
@Composable
fun PayoutDestinationsSection(
    destinations: List<PayoutDestinationEntity>,
    onAddDestination: () -> Unit,
    onUseDestination: (PayoutDestinationEntity) -> Unit,
    onEditDestination: (PayoutDestinationEntity) -> Unit,
    onDeleteDestination: (PayoutDestinationEntity) -> Unit,
    onSetDefaultDestination: (PayoutDestinationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Payout destinations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saved once - every payout after this is pick, amount, send",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onAddDestination,
                modifier = Modifier.testTag("add_payout_destination_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add", color = OceanBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        if (destinations.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OceanBlue.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = OceanBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "No payout destination yet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Text(
                        text = "Add the bank account (or PayPal) that should receive your money. " +
                            "You only type your IBAN once - after that, payouts take seconds.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                    Button(
                        onClick = onAddDestination,
                        colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_first_payout_destination_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add your payout destination", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            destinations.forEach { destination ->
                PayoutDestinationRow(
                    destination = destination,
                    onUse = { onUseDestination(destination) },
                    onEdit = { onEditDestination(destination) },
                    onDelete = { onDeleteDestination(destination) },
                    onSetDefault = { onSetDefaultDestination(destination) }
                )
            }
        }
    }
}

@Composable
private fun PayoutDestinationRow(
    destination: PayoutDestinationEntity,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetDefault: () -> Unit
) {
    val type = destination.destinationType
    val tint = destinationTypeColor(type)
    var menuExpanded by remember(destination.id) { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (destination.isDefault) 1.5.dp else 1.dp,
            color = if (destination.isDefault) OceanBlue.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onUse() }
            .testTag("payout_destination_${destination.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = destinationTypeIcon(type),
                    contentDescription = type.label,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = destination.displayLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    if (destination.isDefault) {
                        Spacer(modifier = Modifier.width(8.dp))
                        DefaultDestinationChip()
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = destination.maskedAccount,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = listOf(destination.bankName, PayoutDestinationValidator.arrivalHint(type))
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Destination options for ${destination.displayLabel}"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onUse()
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Use for payout")
                            }
                        }
                    )
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Edit destination")
                            }
                        }
                    )
                    if (!destination.isDefault) {
                        DropdownMenuItem(
                            onClick = {
                                menuExpanded = false
                                onSetDefault()
                            },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Make default")
                                }
                            }
                        )
                    }
                    DropdownMenuItem(
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = StatusOverdue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Delete destination", color = StatusOverdue)
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * One selectable destination inside the payout checkout. Radio-style so the
 * "where is my money going?" answer is visible at a glance before sending.
 */
@Composable
fun SavedPayoutDestinationOption(
    destination: PayoutDestinationEntity,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = destination.destinationType
    val tint = destinationTypeColor(type)

    Surface(
        color = if (selected) OceanBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) OceanBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("checkout_destination_${destination.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Radio indicator
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(2.dp, if (selected) OceanBlue else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(OceanBlue)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = destinationTypeIcon(type),
                    contentDescription = type.label,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = destination.displayLabel,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    if (destination.isDefault) {
                        Spacer(modifier = Modifier.width(8.dp))
                        DefaultDestinationChip()
                    }
                }
                Text(
                    text = listOf(destination.maskedAccount, destination.bankName)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = PayoutDestinationValidator.arrivalHint(type).removePrefix("Arrives "),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
        }
    }
}

/**
 * Add/edit form for a payout destination.
 *
 * Designed to be typed once and never again: the IBAN is grouped as you
 * type, the bank name is recognised from Dutch IBANs automatically, and
 * every field is checked live (IBAN mod-97, BIC shape, PayPal e-mail)
 * instead of failing silently at submit time.
 */
@Composable
fun PayoutDestinationEditorDialog(
    existing: PayoutDestinationEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        type: PayoutDestinationType,
        label: String,
        recipientName: String,
        bankName: String,
        account: String,
        bic: String,
        makeDefault: Boolean
    ) -> Unit
) {
    var selectedType by remember(existing?.id) {
        mutableStateOf(existing?.destinationType ?: PayoutDestinationType.SEPA_BANK)
    }
    var label by remember(existing?.id) { mutableStateOf(existing?.label ?: "") }
    var recipientName by remember(existing?.id) { mutableStateOf(existing?.recipientName ?: "") }
    var bankName by remember(existing?.id) { mutableStateOf(existing?.bankName ?: "") }
    var account by remember(existing?.id) { mutableStateOf(existing?.account ?: "") }
    var bic by remember(existing?.id) { mutableStateOf(existing?.bic ?: "") }
    var makeDefault by remember(existing?.id) { mutableStateOf(existing?.isDefault == true) }
    var attemptedSave by remember(existing?.id) { mutableStateOf(false) }
    var lastAutoBank by remember(existing?.id) { mutableStateOf<String?>(null) }
    // Generated up-front for a new destination so the caller (e.g. payout
    // checkout) can pre-select the destination that is about to be saved.
    val newDestinationId by remember(existing?.id) {
        mutableStateOf("PDST-${(System.currentTimeMillis() % 100000).toString().padStart(5, '0')}")
    }

    val usesEmail = PayoutDestinationValidator.usesEmailAccount(selectedType)
    val detectedBank = if (usesEmail) null else PayoutDestinationValidator.bankNameFromIban(account)

    // Recognise the bank from the IBAN while typing, without overwriting a
    // bank name the merchant deliberately typed themselves.
    LaunchedEffect(account, selectedType) {
        if (!usesEmail) {
            val detected = PayoutDestinationValidator.bankNameFromIban(account)
            if (detected != null && (bankName.isBlank() || bankName == lastAutoBank)) {
                bankName = detected
                lastAutoBank = detected
            } else if (detected == null) {
                lastAutoBank = null
            }
        }
    }

    val errors = PayoutDestinationValidator.validate(selectedType, label, recipientName, bankName, account, bic)
    val labelError = errors[PayoutDestinationValidator.FIELD_LABEL]
        ?.takeIf { attemptedSave || label.isNotBlank() }
    val recipientError = errors[PayoutDestinationValidator.FIELD_RECIPIENT]
        ?.takeIf { attemptedSave || recipientName.isNotBlank() }
    val bankError = errors[PayoutDestinationValidator.FIELD_BANK]?.takeIf { attemptedSave }
    val accountError = errors[PayoutDestinationValidator.FIELD_ACCOUNT]
        ?.takeIf { attemptedSave || account.isNotBlank() }
    val bicError = errors[PayoutDestinationValidator.FIELD_BIC]
        ?.takeIf { attemptedSave || bic.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(OceanBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (existing == null) Icons.Default.Add else Icons.Default.Edit,
                        contentDescription = null,
                        tint = OceanBlue,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (existing == null) "Add payout destination" else "Edit payout destination",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Saved once - payouts afterwards take seconds",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Rail selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val typeOptions = listOf(
                        PayoutDestinationType.SEPA_BANK to "SEPA",
                        PayoutDestinationType.PAYPAL to "PayPal",
                        PayoutDestinationType.STRIPE_CONNECT to "Stripe",
                        PayoutDestinationType.SWIFT_INTERNATIONAL to "SWIFT"
                    )
                    typeOptions.forEach { (type, shortLabel) ->
                        val isSelected = selectedType == type
                        Surface(
                            color = if (isSelected) OceanBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, if (isSelected) OceanBlue else Color.Transparent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedType = type }
                                .testTag("pdest_type_${type.name}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = destinationTypeIcon(type),
                                    contentDescription = shortLabel,
                                    tint = if (isSelected) OceanBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = shortLabel,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) OceanBlue else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "${selectedType.label} • ${PayoutDestinationValidator.arrivalHint(selectedType)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Name for this destination") },
                    placeholder = { Text(PayoutDestinationValidator.suggestedLabel(selectedType, bankName.ifBlank { detectedBank ?: "" }, account)) },
                    isError = labelError != null,
                    supportingText = {
                        Text(
                            text = labelError ?: "A short name so you recognise it in the payout picker",
                            color = if (labelError != null) StatusOverdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdest_label_input")
                )

                OutlinedTextField(
                    value = recipientName,
                    onValueChange = { recipientName = it },
                    label = { Text(if (usesEmail) "PayPal account name (optional)" else "Beneficiary name") },
                    placeholder = { Text(if (usesEmail) "e.g. Oistars International B.V." else "Account holder name") },
                    isError = recipientError != null,
                    supportingText = {
                        recipientError?.let { message ->
                            Text(message, color = StatusOverdue, fontSize = 11.sp)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdest_recipient_input")
                )

                if (!usesEmail) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank name") },
                        placeholder = { Text("Recognised automatically from the IBAN") },
                        isError = bankError != null,
                        supportingText = {
                            Text(
                                text = bankError ?: detectedBank?.let { "Recognised from IBAN: $it" } ?: "Start typing the IBAN and we recognise the bank",
                                color = if (bankError != null) StatusOverdue else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdest_bank_input")
                    )
                }

                OutlinedTextField(
                    value = account,
                    onValueChange = { raw ->
                        account = if (usesEmail) {
                            raw
                        } else {
                            val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(34)
                            PayoutDestinationValidator.formatIban(cleaned)
                        }
                    },
                    label = { Text(if (usesEmail) "PayPal e-mail address" else "IBAN") },
                    placeholder = { Text(if (usesEmail) "finance@yourcompany.eu" else "NL00 BANK 0000 0000 00") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (usesEmail) KeyboardType.Email else KeyboardType.Text,
                        capitalization = if (usesEmail) KeyboardCapitalization.None else KeyboardCapitalization.Characters
                    ),
                    isError = accountError != null,
                    supportingText = {
                        Text(
                            text = accountError ?: if (!usesEmail && PayoutDestinationValidator.isValidIban(account)) {
                                "Valid IBAN - checksum verified"
                            } else if (usesEmail) {
                                "Payouts will be sent to this verified PayPal account"
                            } else {
                                "We verify the IBAN checksum while you type"
                            },
                            color = when {
                                accountError != null -> StatusOverdue
                                !usesEmail && PayoutDestinationValidator.isValidIban(account) -> StatusPaid
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdest_account_input")
                )

                if (!usesEmail) {
                    OutlinedTextField(
                        value = bic,
                        onValueChange = { bic = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(11) },
                        label = {
                            Text(
                                if (selectedType == PayoutDestinationType.SWIFT_INTERNATIONAL) "BIC / SWIFT code"
                                else "BIC / SWIFT code (optional)"
                            )
                        },
                        placeholder = { Text("INGBNL2A") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            capitalization = KeyboardCapitalization.Characters
                        ),
                        isError = bicError != null,
                        supportingText = {
                            bicError?.let { message ->
                                Text(message, color = StatusOverdue, fontSize = 11.sp)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdest_bic_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Switch(
                        checked = makeDefault,
                        onCheckedChange = { makeDefault = it },
                        enabled = existing?.isDefault != true,
                        modifier = Modifier.testTag("pdest_make_default_switch")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Use as default destination", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (existing?.isDefault == true) {
                                "This is your current default"
                            } else {
                                "Pre-selected whenever you request a payout"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSave = true
                    if (errors.isEmpty()) {
                        onSave(
                            existing?.id ?: newDestinationId,
                            selectedType, label, recipientName, bankName, account, bic, makeDefault
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("save_payout_destination_btn")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (existing == null) "Add destination" else "Save destination", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

