package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.media.ImageAssetHelper
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaFormatters
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.CinovaGradientButton
import com.example.ui.components.CinovaRemoteOrAssetImage
import com.example.ui.components.PaymentStatusChip
import com.example.ui.components.ShimmerBox
import com.example.ui.components.SubscriptionStatusChip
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
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.launch

@Composable
fun UserSubscriptionsScreen(
    account: CinovaAccount,
    plans: List<SubscriptionPlan>,
    plansLoading: Boolean,
    requests: List<PaymentRequest>,
    nowTickMillis: Long,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    onRequestAsset: (String) -> Unit,
    onSubmitPaymentRequest: (SubscriptionPlan, String, () -> Unit) -> Unit,
    onCancelPendingRequest: (String) -> Unit,
    onShowError: (String) -> Unit,
) {
    var selectedPlanForCheckout by remember { mutableStateOf<SubscriptionPlan?>(null) }

    if (selectedPlanForCheckout != null) {
        val plan = selectedPlanForCheckout!!
        val hasActive = account.hasActiveUnexpiredSubscription(nowTickMillis)
        ManualQrCheckoutScreen(
            plan = plan,
            hasActiveSubscription = hasActive,
            currentExpiryLabel = CinovaFormatters.formatDateTime(account.subscriptionExpiresAt),
            imageCache = imageCache,
            isBusy = isBusy,
            onRequestAsset = onRequestAsset,
            onSubmitScreenshot = { base64 ->
                onSubmitPaymentRequest(plan, base64) {
                    selectedPlanForCheckout = null
                }
            },
            onError = onShowError,
            onBack = { selectedPlanForCheckout = null }
        )
        return
    }

    val status = account.effectiveSubscriptionStatus(nowTickMillis)
    val normalPlans = plans.filter { it.tierEnum() == PlanTier.NORMAL }
    val silverPlans = plans.filter { it.tierEnum() == PlanTier.SILVER }
    val goldenPlans = plans.filter { it.tierEnum() == PlanTier.GOLDEN }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Subscriptions",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
        }

        // Current status card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (status == SubscriptionStatus.ACTIVE) StatusGreenContainer.copy(alpha = 0.65f) else CinemaSurface,
                border = BorderStroke(
                    1.dp,
                    when (status) {
                        SubscriptionStatus.ACTIVE -> StatusGreen.copy(alpha = 0.5f)
                        SubscriptionStatus.EXPIRED, SubscriptionStatus.CANCELED -> StatusRed.copy(alpha = 0.45f)
                        SubscriptionStatus.NONE -> CinemaBorder
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Current Plan", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                        SubscriptionStatusChip(status = status)
                    }
                    when (status) {
                        SubscriptionStatus.ACTIVE -> {
                            Text(
                                text = account.activePlanName ?: "Cinova Plan",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            account.tierEnum()?.let { TierBadge(it) }
                            Text(
                                text = "Activated: ${CinovaFormatters.formatDateTime(account.subscriptionStartAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Expires: ${CinovaFormatters.formatDateTime(account.subscriptionExpiresAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.35f)
                            ) {
                                Text(
                                    text = CinovaFormatters.formatRemainingTime(account.subscriptionExpiresAt, nowTickMillis),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = StatusGreen,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        SubscriptionStatus.EXPIRED -> {
                            Text("Subscription expired", style = MaterialTheme.typography.titleLarge, color = StatusRed)
                            Text(
                                text = "Your previous plan expired on ${CinovaFormatters.formatDateTime(account.subscriptionExpiresAt)}. Choose a plan below to renew streaming access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        SubscriptionStatus.CANCELED -> {
                            Text("Subscription canceled", style = MaterialTheme.typography.titleLarge, color = StatusRed)
                            Text("Select any active plan below to restore full catalog access.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        SubscriptionStatus.NONE -> {
                            Text("No Active Subscription", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("Pick a plan below, scan the QR code via eSewa, Khalti, or mobile banking, and upload your screenshot to unlock every movie.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        if (plansLoading) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)))
                    }
                }
            }
        } else if (plans.isEmpty()) {
            item {
                CinovaEmptyState(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "No Plans Available Yet",
                    subtitle = "Subscription plans created by the Cinova administrator will appear here automatically."
                )
            }
        } else {
            val groups = listOf(
                PlanTier.NORMAL to normalPlans,
                PlanTier.SILVER to silverPlans,
                PlanTier.GOLDEN to goldenPlans,
            )
            groups.forEach { (tier, tierPlans) ->
                if (tierPlans.isNotEmpty()) {
                    item(key = "tier_header_${tier.name}") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            TierBadge(tier = tier)
                            Text(
                                text = "${tier.label} Tier (${tier.priceRangeLabel})",
                                style = MaterialTheme.typography.titleMedium,
                                color = tierAccentColor(tier)
                            )
                        }
                    }
                    items(tierPlans, key = { it.id }) { plan ->
                        val hasPending = requests.any { it.planId == plan.id && it.statusEnum() == PaymentStatus.PENDING }
                        TierPlanCard(
                            plan = plan,
                            isPending = hasPending,
                            onBuyClick = { selectedPlanForCheckout = plan }
                        )
                    }
                }
            }
        }

        // User's own payment request history
        if (requests.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = CinovaGold)
                    Text("My Payment Requests", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
            }
            items(requests, key = { "req_${it.id}" }) { req ->
                UserPaymentRequestCard(
                    request = req,
                    onCancelPending = { onCancelPendingRequest(req.id) },
                    onResubmit = {
                        plans.firstOrNull { it.id == req.planId }?.let { selectedPlanForCheckout = it }
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun TierPlanCard(
    plan: SubscriptionPlan,
    isPending: Boolean,
    onBuyClick: () -> Unit,
) {
    val tier = plan.tierEnum()
    val accent = tierAccentColor(tier)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = tierCardBorder(tier),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tierCardBackground(tier))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = plan.formattedDuration(),
                        style = MaterialTheme.typography.bodySmall,
                        color = accent
                    )
                }
                TierBadge(tier = tier)
            }
            Text(
                text = CinovaFormatters.formatNpr(plan.priceNpr),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = plan.description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onBuyClick,
                enabled = !isPending,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tier == PlanTier.GOLDEN) CinovaGold else accent,
                    contentColor = Color(0xFF140D00),
                    disabledContainerColor = CinemaSurfaceHigh,
                    disabledContentColor = TextSecondary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("buy_plan_${plan.id}")
            ) {
                Text(
                    text = if (isPending) "Pending Verification" else "Buy Plan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun UserPaymentRequestCard(
    request: PaymentRequest,
    onCancelPending: () -> Unit,
    onResubmit: () -> Unit,
) {
    val status = request.statusEnum()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(request.planName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "${CinovaFormatters.formatNpr(request.planPriceNpr)} • ${request.formattedDuration()}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = CinovaGoldSoft
                    )
                }
                PaymentStatusChip(status = status)
            }
            Text(
                text = "Submitted: ${CinovaFormatters.formatDateTime(request.submittedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
            when (status) {
                PaymentStatus.APPROVED -> {
                    Surface(shape = RoundedCornerShape(10.dp), color = StatusGreenContainer) {
                        Text(
                            text = "Your ${request.planName} subscription has been approved. Enjoy watching on Cinova!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF86EFAC),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                PaymentStatus.REJECTED -> {
                    Surface(shape = RoundedCornerShape(10.dp), color = StatusRedContainer) {
                        Text(
                            text = "Reason: ${request.rejectionReason.ifBlank { "Payment could not be verified." }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFB4B4),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    TextButton(onClick = onResubmit, modifier = Modifier.height(48.dp)) {
                        Text("Submit New Request", color = CinovaGold, fontWeight = FontWeight.Bold)
                    }
                }
                PaymentStatus.PENDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Awaiting admin verification",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinovaGoldSoft
                        )
                        TextButton(onClick = onCancelPending, modifier = Modifier.height(48.dp)) {
                            Text("Cancel", color = TextSecondary)
                        }
                    }
                }
                PaymentStatus.CANCELED -> Unit
            }
        }
    }
}

@Composable
private fun ManualQrCheckoutScreen(
    plan: SubscriptionPlan,
    hasActiveSubscription: Boolean,
    currentExpiryLabel: String,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    onRequestAsset: (String) -> Unit,
    onSubmitScreenshot: (String) -> Unit,
    onError: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screenshotBase64 by remember { mutableStateOf<String?>(null) }
    var screenshotPreview by remember { mutableStateOf<Bitmap?>(null) }
    var isEncoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncoding = true
            scope.launch {
                val encoded = ImageAssetHelper.encodeUriToJpeg(context, uri, maxDimensionPx = 1024)
                isEncoding = false
                encoded.onSuccess {
                    screenshotBase64 = it.base64Data
                    screenshotPreview = it.previewBitmap
                }.onFailure { err ->
                    onError(err.message ?: "Failed to process screenshot.")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("Complete QR Payment", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Plan summary
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = tierCardBorder(plan.tierEnum()),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(tierCardBackground(plan.tierEnum()))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(plan.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        TierBadge(tier = plan.tierEnum())
                    }
                    Text(
                        text = "${CinovaFormatters.formatNpr(plan.priceNpr)} • ${plan.formattedDuration()}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = tierAccentColor(plan.tierEnum())
                    )
                    if (hasActiveSubscription) {
                        Text(
                            text = "Renewal note: Your current active plan runs until $currentExpiryLabel. Approving this plan will extend your access from that expiry date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinovaGoldSoft
                        )
                    }
                }
            }

            // QR Code & Instructions
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CinemaSurface,
                border = BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Scan to Pay (eSewa / Khalti / Mobile Banking)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (plan.qrAssetId.isNotBlank() || plan.qrImageUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            modifier = Modifier.size(230.dp)
                        ) {
                            CinovaRemoteOrAssetImage(
                                url = plan.qrImageUrl,
                                assetId = plan.qrAssetId,
                                imageCache = imageCache,
                                onRequestAsset = onRequestAsset,
                                contentDescription = "${plan.name} payment QR code",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CinemaSurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(48.dp))
                                Text("No QR uploaded yet", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CinemaSurfaceHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Payment Instructions", style = MaterialTheme.typography.labelLarge, color = CinovaGold)
                            Text(plan.paymentInstructions, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
            }

            // Screenshot upload
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CinemaSurface,
                border = BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Upload Payment Screenshot", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "Your screenshot is stored privately and visible only to you and the Cinova admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        textAlign = TextAlign.Center
                    )

                    if (isEncoding) {
                        CircularProgressIndicator(color = CinovaGold, modifier = Modifier.size(32.dp))
                    } else if (screenshotPreview != null) {
                        Image(
                            bitmap = screenshotPreview!!.asImageBitmap(),
                            contentDescription = "Uploaded payment screenshot preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(18.dp))
                            Text("Screenshot ready", style = MaterialTheme.typography.bodySmall, color = StatusGreen)
                        }
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            border = BorderStroke(1.dp, CinemaBorder),
                            modifier = Modifier.height(48.dp).testTag("replace_screenshot_button")
                        ) {
                            Text("Replace Screenshot", color = TextPrimary)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("upload_screenshot_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = CinovaGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select Transaction Screenshot", color = CinovaGold, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (screenshotBase64 != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        CinovaGradientButton(
                            text = if (isBusy) "Submitting..." else "Submit Request",
                            enabled = !isBusy,
                            onClick = { onSubmitScreenshot(screenshotBase64!!) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "submit_payment_request_button"
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
