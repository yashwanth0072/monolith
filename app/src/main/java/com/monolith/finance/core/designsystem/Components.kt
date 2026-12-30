package com.monolith.finance.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.finance.core.money.Money
import com.monolith.finance.core.money.MoneyFormatter
import com.monolith.finance.core.util.DateUtils
import com.monolith.finance.domain.model.EntryKind
import com.monolith.finance.domain.model.LedgerEntryDetail

@Composable
fun MonolithCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    containerColor: Color = MonolithColors.Surface,
    borderColor: Color = MonolithColors.OutlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .then(clickModifier),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun MonolithTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MonolithColors.PrimaryText,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.SecondaryText,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color = MonolithColors.Surface,
    tint: Color = MonolithColors.SecondaryText,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, MonolithColors.OutlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MonolithColors.PrimaryText,
            contentColor = MonolithColors.OnPrimary,
            disabledContainerColor = MonolithColors.SurfaceFloating,
            disabledContentColor = MonolithColors.MutedText,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MonolithColors.Outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MonolithColors.SurfaceElevated,
            contentColor = MonolithColors.PrimaryText,
            disabledContentColor = MonolithColors.MutedText,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun MonolithTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    leadingIcon: ImageVector? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = MonolithColors.MutedText) } },
        singleLine = singleLine,
        enabled = enabled,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) } },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MonolithColors.PrimaryText,
            unfocusedTextColor = MonolithColors.PrimaryText,
            disabledTextColor = MonolithColors.MutedText,
            focusedContainerColor = MonolithColors.Surface,
            unfocusedContainerColor = MonolithColors.Surface,
            disabledContainerColor = MonolithColors.Surface,
            focusedBorderColor = MonolithColors.Outline,
            unfocusedBorderColor = MonolithColors.OutlineVariant,
            disabledBorderColor = MonolithColors.OutlineVariant,
            errorBorderColor = MonolithColors.Error,
            focusedLabelColor = MonolithColors.SecondaryText,
            unfocusedLabelColor = MonolithColors.SecondaryText,
            errorLabelColor = MonolithColors.Error,
            cursorColor = MonolithColors.PrimaryText,
            errorSupportingTextColor = MonolithColors.Error,
        ),
    )
}

@Composable
fun MonolithDropdown(
    label: String,
    selectedText: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MonolithColors.SecondaryText,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MonolithColors.Surface)
                    .border(1.dp, MonolithColors.OutlineVariant, RoundedCornerShape(16.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedText.ifBlank { "Select" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedText.isBlank()) MonolithColors.MutedText else MonolithColors.PrimaryText,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MonolithColors.SurfaceElevated,
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(option, color = MonolithColors.PrimaryText) },
                        onClick = {
                            expanded = false
                            onSelect(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun MonolithDateField(
    label: String,
    epochDay: Long,
    onDateChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MonolithColors.SecondaryText,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MonolithColors.Surface)
                .border(1.dp, MonolithColors.OutlineVariant, RoundedCornerShape(16.dp))
                .clickable { showPicker = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateUtils.formatDate(epochDay),
                style = MaterialTheme.typography.bodyMedium,
                color = MonolithColors.PrimaryText,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (showPicker) {
        val millis = epochDay * MILLIS_PER_DAY
        val state = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { selected ->
                        onDateChange(Math.floorDiv(selected, MILLIS_PER_DAY))
                    }
                    showPicker = false
                }) {
                    Text("Select", color = MonolithColors.PrimaryText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel", color = MonolithColors.SecondaryText)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

@Composable
fun AmountText(
    money: Money,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
    showSymbol: Boolean = true,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MonolithColors.PrimaryText,
    trimZeroPaise: Boolean = true,
) {
    val hidden = LocalHideBalances.current
    val text = when {
        hidden && showSymbol -> "₹ ••••••"
        hidden -> "••••••"
        signed -> MoneyFormatter.formatSigned(money, showSymbol, trimZeroPaise)
        else -> MoneyFormatter.format(money, showSymbol, trimZeroPaise)
    }
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun ProgressBar(
    percent: Int,
    modifier: Modifier = Modifier,
    color: Color = MonolithColors.PrimaryText,
    trackColor: Color = MonolithColors.SurfaceFloating,
    height: Dp = 6.dp,
) {
    val fraction = percent.coerceIn(0, 100) / 100f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color),
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = MonolithColors.SecondaryText)
            }
        }
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MonolithColors.PrimaryText,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.SecondaryText)
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MonolithColors.SecondaryText, modifier = Modifier.size(24.dp))
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MonolithColors.PrimaryText)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MonolithColors.SecondaryText,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(text = actionLabel, onClick = onAction, leadingIcon = Icons.Rounded.Add)
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MonolithColors.SurfaceElevated)
            .border(1.dp, MonolithColors.Error.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = MonolithColors.Error)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MonolithColors.SurfaceElevated,
        titleContentColor = MonolithColors.PrimaryText,
        textContentColor = MonolithColors.SecondaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) MonolithColors.Expense else MonolithColors.PrimaryText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = MonolithColors.SecondaryText)
            }
        },
    )
}

@Composable
fun MonolithSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MonolithColors.PrimaryText)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MonolithColors.OnPrimary,
                checkedTrackColor = MonolithColors.PrimaryText,
                uncheckedThumbColor = MonolithColors.SecondaryText,
                uncheckedTrackColor = MonolithColors.SurfaceFloating,
                uncheckedBorderColor = MonolithColors.Outline,
            ),
        )
    }
}

fun categoryIcon(categoryName: String?): ImageVector = when (categoryName?.lowercase()) {
    "dining" -> Icons.Rounded.Restaurant
    "groceries" -> Icons.Rounded.LocalGroceryStore
    "transport" -> Icons.Rounded.DirectionsCar
    "housing & utilities", "housing", "bills" -> Icons.Rounded.Home
    "shopping" -> Icons.Rounded.ShoppingBag
    "personal care" -> Icons.Rounded.Spa
    "wellness" -> Icons.Rounded.FitnessCenter
    "entertainment" -> Icons.Rounded.Movie
    "health" -> Icons.Rounded.Favorite
    "education" -> Icons.Rounded.School
    "subscriptions" -> Icons.Rounded.Cloud
    "salary" -> Icons.Rounded.Work
    "freelance" -> Icons.Rounded.DesignServices
    "business" -> Icons.Rounded.BusinessCenter
    "interest" -> Icons.Rounded.TrendingUp
    "gift" -> Icons.Rounded.CardGiftcard
    "rent", "other", "other income" -> Icons.Rounded.ReceiptLong
    else -> Icons.Rounded.Category
}

fun entryIcon(kind: EntryKind, categoryName: String?): ImageVector = when (kind) {
    EntryKind.TRANSFER_IN, EntryKind.TRANSFER_OUT -> Icons.Rounded.SwapHoriz
    EntryKind.REFUND -> Icons.Rounded.Undo
    EntryKind.ADJUSTMENT -> Icons.Rounded.AccountBalanceWallet
    EntryKind.LOAN_DISBURSEMENT, EntryKind.LOAN_REPAYMENT_PRINCIPAL, EntryKind.LOAN_REPAYMENT_INTEREST -> Icons.Rounded.AccountBalance
    else -> categoryIcon(categoryName)
}

@Composable
fun TransactionRow(
    detail: LedgerEntryDetail,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val entry = detail.entry
    val positive = entry.amount.isPositive
    val title = entry.description?.takeIf { it.isNotBlank() }
        ?: detail.categoryName
        ?: entry.kind.label
    val subtitleParts = buildList {
        detail.categoryName?.takeIf { it.isNotBlank() }?.let { add(it) }
        detail.instrumentName?.takeIf { it.isNotBlank() }?.let { add(it) }
        add(detail.accountName)
    }
    val rowModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(rowModifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = entryIcon(entry.kind, detail.categoryName),
                contentDescription = null,
                tint = MonolithColors.SecondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MonolithColors.PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${subtitleParts.joinToString(" · ")} · ${DateUtils.formatShortDate(entry.dateEpochDay)}",
                style = MaterialTheme.typography.bodySmall,
                color = MonolithColors.SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        AmountText(
            money = entry.amount,
            modifier = Modifier,
            signed = entry.kind == EntryKind.INCOME || entry.kind == EntryKind.REFUND || entry.kind == EntryKind.EXPENSE,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = when {
                entry.kind == EntryKind.TRANSFER_IN || entry.kind == EntryKind.TRANSFER_OUT -> MonolithColors.SecondaryText
                entry.kind == EntryKind.LOAN_DISBURSEMENT || entry.kind == EntryKind.LOAN_REPAYMENT_PRINCIPAL || entry.kind == EntryKind.LOAN_REPAYMENT_INTEREST -> MonolithColors.SecondaryText
                positive -> MonolithColors.Income
                else -> MonolithColors.Expense
            },
        )
    }
}

@Composable
fun AmountKeypadHint() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 1.dp),
    )
}

@Composable
fun SmallTag(text: String, color: Color = MonolithColors.SecondaryText, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MonolithColors.SurfaceElevated)
            .border(1.dp, MonolithColors.OutlineVariant, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun AddIconButton(onClick: () -> Unit, contentDescription: String = "Add", modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = MonolithColors.SurfaceElevated,
        border = BorderStroke(1.dp, MonolithColors.Outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, contentDescription = contentDescription, tint = MonolithColors.PrimaryText, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun IconActionRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = MonolithColors.PrimaryText) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(MonolithColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tint)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MonolithColors.SecondaryText)
            }
        }
    }
}
