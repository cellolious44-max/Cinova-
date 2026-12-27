package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.media.ImageAssetHelper
import com.example.data.model.CinovaFormatters
import com.example.data.model.DurationUnit
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionPlan
import com.example.ui.components.CinovaConfirmDialog
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.PaymentStatusChip
import com.example.ui.components.TierBadge
import com.example.ui.components.tierAccentColor
import com.example.ui.components.tierCardBackground
import com.example.ui.components.tierCardBorder
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.launch

@Composable
fun AdminSubscriptionsScreen(
    plans: List<SubscriptionPlan>,
    paymentRequests: List<PaymentRequest>,
    isBusy: Boolean,
    loadPrivateScreenshot: suspend (String) -> Bitmap?,
    onSavePlan: (
        existingId: String?,
        name: String,
        priceNpr: Long,
        durationAmount: Long,
        durationUnit: DurationUnit,
        description: String,
        qrImageUrl: String,
        existingQrAssetId: String,
        newQrBase64: String?,
        paymentInstructions: String,
        active: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onTogglePlanActive: (SubscriptionPlan) -> Unit,
    onDeletePlan: (SubscriptionPlan) -> Unit,
    onApproveRequest: (PaymentRequest) -> Unit,
    onRejectRequest: (PaymentRequest, String) -> Unit,
    onShowError: (String) -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Plans, 1 = Payment Requests
    var editingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var showPlanForm by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var reqFilter by remember { mutableStateOf(PaymentStatus.PENDING) }
    var reviewingRequest by remember { mutableStateOf<PaymentRequest?>(null) }

    val pendingCount = paymentRequests.count { it.statusEnum() == PaymentStatus.PENDING }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Subscriptions", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaSurface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Plans (${plans.size})", "Requests ($pendingCount)").forEachIndexed { idx, label ->
                    val active = subTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CinovaGold else Color.Transparent)
                            .clickable { subTab = idx }
                            .testTag("admin_sub_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (active) Color(0xFF140D00) else TextSecondary
                        )
                    }
                }
            }
        }

        if (subTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Button(
                        onClick = {
                            editingPlan = null
                            showPlanForm = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_plan_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Subscription Plan", fontWeight = FontWeight.Bold)
                    }
                }

                if (plans.isEmpty()) {
                    item {
                        CinovaEmptyState(
                            icon = Icons.Outlined.WorkspacePremium,
                            title = "No Plans Created",
                            subtitle = "Create plans in NPR with custom durations and QR codes. Tiers (Normal, Silver, Golden) are assigned automatically."
                        )
                    }
                } else {
                    items(plans, key = { it.id }) { plan ->
                        val tier = plan.tierEnum()
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            border = tierCardBorder(tier),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(tierCardBackground(tier))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(plan.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                    TierBadge(tier)
                                }
                                Text(
                                    text = "${CinovaFormatters.formatNpr(plan.priceNpr)} • ${plan.formattedDuration()}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = tierAccentColor(tier)
                                )
                                Text(plan.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = plan.active,
                                            onCheckedChange = { onTogglePlanActive(plan) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (plan.active) "Active" else "Inactive", style = MaterialTheme.typography.labelSmall, color = if (plan.active) StatusGreen else TextTertiary)
                                    }
                                    Row {
                                        IconButton(onClick = { editingPlan = plan; showPlanForm = true }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit plan", tint = CinovaGold)
                                        }
                                        IconButton(onClick = { planToDelete = plan }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete plan", tint = StatusRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        } else {
            val filteredReqs = paymentRequests.filter { it.statusEnum() == reqFilter }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentStatus.entries.forEach { st ->
                        val active = reqFilter == st
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) CinovaGold else CinemaSurface,
                            border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { reqFilter = st }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = st.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                    color = if (active) Color(0xFF140D00) else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (filteredReqs.isEmpty()) {
                    CinovaEmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No ${reqFilter.name.lowercase()} requests",
                        subtitle = "User QR payment submissions will show up here for verification."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredReqs, key = { it.id }) { req ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CinemaSurface,
                                border = BorderStroke(1.dp, CinemaBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { reviewingRequest = req }
                                    .testTag("admin_req_card_${req.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(req.username, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        PaymentStatusChip(req.statusEnum())
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(req.planName, style = MaterialTheme.typography.bodyMedium, color = CinovaGoldSoft)
                                        TierBadge(req.tierEnum())
                                    }
                                    Text(
                                        text = "${CinovaFormatters.formatNpr(req.planPriceNpr)} • ${req.formattedDuration()}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "Submitted: ${CinovaFormatters.formatDateTime(req.submittedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                    Text(
                                        text = "Tap to preview screenshot & review",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinovaGold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlanForm) {
        AdminPlanFormDialog(
            initial = editingPlan,
            isBusy = isBusy,
            onSave = { name, price, amt, unit, desc, qrUrl, qrAsset, newQr, instr, active ->
                onSavePlan(editingPlan?.id, name, price, amt, unit, desc, qrUrl, qrAsset, newQr, instr, active) {
                    showPlanForm = false
                }
            },
            onError = onShowError,
            onDismiss = { showPlanForm = false }
        )
    }

    if (planToDelete != null) {
        CinovaConfirmDialog(
            title = "Delete Plan?",
            message = "Delete \"${planToDelete!!.name}\"? Historical subscription records will remain preserved.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val p = planToDelete!!
                planToDelete = null
                onDeletePlan(p)
            },
            onDismiss = { planToDelete = null }
        )
    }

    if (reviewingRequest != null) {
        AdminPaymentReviewDialog(
            request = reviewingRequest!!,
            isBusy = isBusy,
            loadPrivateScreenshot = loadPrivateScreenshot,
            onApprove = {
                val r = reviewingRequest!!
                reviewingRequest = null
                onApproveRequest(r)
            },
            onReject = { reason ->
                val r = reviewingRequest!!
                reviewingRequest = null
                onRejectRequest(r, reason)
            },
            onDismiss = { reviewingRequest = null }
        )
    }
}

@Composable
private fun AdminPlanFormDialog(
    initial: SubscriptionPlan?,
    isBusy: Boolean,
    onSave: (
        name: String,
        priceNpr: Long,
        durationAmount: Long,
        durationUnit: DurationUnit,
        description: String,
        qrImageUrl: String,
        existingQrAssetId: String,
        newQrBase64: String?,
        paymentInstructions: String,
        active: Boolean,
    ) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var priceStr by remember { mutableStateOf(initial?.priceNpr?.toString() ?: "499") }
    var durationStr by remember { mutableStateOf(initial?.durationAmount?.toString() ?: "1") }
    var unit by remember { mutableStateOf(initial?.durationUnitEnum() ?: DurationUnit.MONTHS) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var instructions by remember { mutableStateOf(initial?.paymentInstructions.orEmpty().ifBlank { "Scan the QR using eSewa, Khalti, or Mobile Banking and include your Cinova username in remarks." }) }
    var qrUrl by remember { mutableStateOf(initial?.qrImageUrl.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var newQrB64 by remember { mutableStateOf<String?>(null) }
    var qrPreview by remember { mutableStateOf<Bitmap?>(null) }

    val parsedPrice = priceStr.toLongOrNull() ?: 0L
    val autoTier = PlanTier.fromPrice(parsedPrice)

    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                ImageAssetHelper.encodeUriToJpeg(context, uri, maxDimensionPx = 800).onSuccess {
                    newQrB64 = it.base64Data
                    qrPreview = it.previewBitmap
                }.onFailure { onError(it.message ?: "QR image encoding failed") }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaSurface,
        title = { Text(if (initial == null) "Create Plan" else "Edit Plan", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name (e.g. 1-Month Pro)") }, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth().testTag("plan_name_input"))
                OutlinedTextField(value = priceStr, onValueChange = { priceStr = it.filter(Char::isDigit) }, label = { Text("Price (NPR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth().testTag("plan_price_input"))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Auto Tier:", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    TierBadge(autoTier)
                    Text(autoTier.priceRangeLabel, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = durationStr, onValueChange = { durationStr = it.filter(Char::isDigit).take(4) }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.weight(0.45f))
                    Column(modifier = Modifier.weight(0.55f)) {
                        Text("Unit", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DurationUnit.entries.forEach { u ->
                                val chosen = u == unit
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (chosen) CinovaGold else CinemaSurfaceHigh,
                                    modifier = Modifier.weight(1f).height(48.dp).clickable { unit = u }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(u.name.first().toString(), color = if (chosen) Color(0xFF140D00) else TextSecondary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Text("Selected: ${unit.format(durationStr.toLongOrNull() ?: 1L)}", style = MaterialTheme.typography.labelSmall, color = CinovaGoldSoft)
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, maxLines = 3, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Payment Instructions") }, minLines = 2, maxLines = 4, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("upload_plan_qr_button")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = CinovaGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (qrPreview != null) "QR Selected (Tap to Replace)" else "Upload QR Payment Image", color = CinovaGold)
                }
                if (qrPreview != null) {
                    Image(
                        bitmap = qrPreview!!.asImageBitmap(),
                        contentDescription = "QR preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(120.dp).background(Color.White, RoundedCornerShape(8.dp)).padding(4.dp)
                    )
                }
                OutlinedTextField(value = qrUrl, onValueChange = { qrUrl = it }, label = { Text("Or QR Image URL (opt)") }, singleLine = true, colors = cinovaTextFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Active (visible to users)", color = TextPrimary)
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140D00), checkedTrackColor = CinovaGold)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, parsedPrice, (durationStr.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                        unit, description, qrUrl, initial?.qrAssetId.orEmpty(), newQrB64, instructions, active
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                modifier = Modifier.testTag("save_plan_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Plan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

@Composable
private fun AdminPaymentReviewDialog(
    request: PaymentRequest,
    isBusy: Boolean,
    loadPrivateScreenshot: suspend (String) -> Bitmap?,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadingImg by remember { mutableStateOf(true) }
    var rejectReason by remember { mutableStateOf("") }

    LaunchedEffect(request.screenshotAssetId) {
        loadingImg = true
        bitmap = loadPrivateScreenshot(request.screenshotAssetId)
        loadingImg = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaSurface,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Review Payment", color = TextPrimary)
                PaymentStatusChip(request.statusEnum())
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("User: ${request.username}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Plan: ${request.planName} (${request.tierEnum().label})", style = MaterialTheme.typography.bodyMedium, color = CinovaGoldSoft)
                    Text("${CinovaFormatters.formatNpr(request.planPriceNpr)} • ${request.formattedDuration()}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextSecondary)
                    Text("Submitted: ${CinovaFormatters.formatDateTime(request.submittedAt)}", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaBlack),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadingImg -> CircularProgressIndicator(color = CinovaGold)
                        bitmap != null -> Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "Payment transaction screenshot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Text("Screenshot unavailable", color = TextTertiary)
                    }
                }

                if (request.statusEnum() == PaymentStatus.PENDING) {
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Rejection reason (if rejecting)") },
                        singleLine = true,
                        colors = cinovaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onReject(rejectReason) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusRedContainer, contentColor = StatusRed),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("reject_payment_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reject")
                        }
                        Button(
                            onClick = onApprove,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen, contentColor = Color(0xFF061B0D)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("approve_payment_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve", fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (request.rejectionReason.isNotBlank()) {
                    Text("Rejection reason: ${request.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = StatusRed)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) } }
    )
}
