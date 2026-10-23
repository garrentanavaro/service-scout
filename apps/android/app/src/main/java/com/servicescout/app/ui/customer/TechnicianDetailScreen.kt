package com.servicescout.app.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.Review
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.CircleSurface
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.FavoriteHeart
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.NeutralSphere
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.RatingStars
import com.servicescout.app.ui.components.Skeleton
import com.servicescout.app.ui.components.SkeletonKind
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastState
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.components.Sphere
import com.servicescout.app.ui.components.CertifiedPill
import com.servicescout.app.ui.components.PriceBuildUp
import com.servicescout.app.ui.components.PromotedPill
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.util.Formatters
import java.util.Calendar

@Composable
fun TechnicianDetailScreen(
    match: TechnicianMatch,
    requestId: String,
    onBack: () -> Unit,
    onBookingSent: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: BookingViewModel = hiltViewModel()
    val profileState by viewModel.profileState.collectAsState()
    val repairRequest by viewModel.repairRequest.collectAsState()
    val bookingState by viewModel.bookingState.collectAsState()
    val favorite by viewModel.favorite.collectAsState()
    val toast = rememberToastState()

    var pickedAt by remember { mutableStateOf<Calendar?>(null) }

    LaunchedEffect(match.id) { viewModel.loadTechnicianProfile(match.id) }
    LaunchedEffect(requestId) { if (requestId.isNotBlank()) viewModel.loadRepairRequest(requestId) }
    LaunchedEffect(bookingState) {
        if (bookingState is BookingState.Success) {
            pickedAt = null
            onBookingSent()
        }
    }

    // Only allow booking while the request is still PENDING. Opened from Saved technicians there is no request.
    val requestIsPending = repairRequest == null || repairRequest?.status == "PENDING"
    val categoryName = repairRequest?.category?.name
    val saved = favorite ?: match.isFavorite
    val savedMessage = stringResource(R.string.favorite_saved_toast, match.name.substringBefore(' '))
    val removedMessage = stringResource(R.string.favorite_removed_toast)

    TechnicianProfileContent(
        match = match,
        categoryName = categoryName,
        reviews = profileState.reviews?.reviews.orEmpty(),
        reviewsLoading = profileState.isLoading,
        canBook = requestId.isNotBlank() && requestIsPending,
        hasRequest = requestId.isNotBlank(),
        saved = saved,
        onToggleFavorite = {
            viewModel.setFavorite(match.id, !saved)
            toast.show(if (saved) removedMessage else savedMessage)
        },
        toast = toast,
        onBack = onBack,
        onChooseTime = { pickBookingDateTime(context, pickedAt ?: defaultBookingTime()) { pickedAt = it } },
    )

    pickedAt?.let { at ->
        ConfirmSheet(
            title = stringResource(R.string.booking_sheet_title),
            confirmText = stringResource(R.string.send_request),
            onConfirm = { viewModel.createBooking(requestId, match.id, at.toApiIso()) },
            onDismiss = { if (bookingState !is BookingState.Loading) pickedAt = null },
            dismissText = stringResource(R.string.change_time),
            onSecondary = { pickBookingDateTime(context, at) { pickedAt = it } },
            loading = bookingState is BookingState.Loading,
        ) {
            BookingSummary(
                match = match,
                categoryName = categoryName,
                at = at,
                onPickDate = { showBookingDatePicker(context, at) { pickedAt = it } },
                onPickTime = { showBookingTimePicker(context, at) { pickedAt = it } },
                error = (bookingState as? BookingState.Error)?.message,
            )
        }
    }
}

/** C5 Technician profile: banner + avatar, serif name, verified badge, stats, pricing, about, reviews, "Choose a time". */
@Composable
private fun TechnicianProfileContent(
    match: TechnicianMatch,
    categoryName: String?,
    reviews: List<Review>,
    reviewsLoading: Boolean,
    canBook: Boolean,
    onBack: () -> Unit,
    onChooseTime: () -> Unit,
    hasRequest: Boolean = true,
    saved: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    toast: ToastState = rememberToastState(),
) {
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(16.dp))
            ProfileHeader(match, saved, onBack, onToggleFavorite)
            PricingCard(match, categoryName)
            if (!match.bio.isNullOrBlank()) {
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.about), horizontalAlignment = Alignment.Start) {
                    Text(match.bio, style = AppType.Body, color = AppColors.InkPrimary)
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.reviews)) {
                when {
                    reviewsLoading -> Skeleton(SkeletonKind.Row)
                    reviews.isEmpty() -> Text(stringResource(R.string.reviews_empty), style = AppType.BodyMuted, textAlign = TextAlign.Center)
                    else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        reviews.forEach { review ->
                            Column {
                                RatingStars(review.rating, size = 14.dp)
                                Text(review.customer?.name.orEmpty(), style = AppType.Micro, color = AppColors.InkSecondary)
                                if (!review.comment.isNullOrBlank()) Text(review.comment, style = AppType.Body, color = AppColors.InkPrimary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(140.dp))
        }
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            ToastHost(toast, Modifier.padding(horizontal = AppSpacing.ScreenMargin))
            if (canBook) {
                PrimaryCta(stringResource(R.string.choose_time), onChooseTime)
            } else {
                BottomActionPanel {
                    val info = if (hasRequest) stringResource(R.string.already_booked) else stringResource(R.string.book_needs_request, match.name.substringBefore(' '))
                    InfoCard(InfoTone.Neutral, Icons.Outlined.Info, info)
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(match: TechnicianMatch, saved: Boolean, onBack: () -> Unit, onToggleFavorite: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .cardShadow(AppShapes.CardXL)
            .clip(AppShapes.CardXL)
            .background(AppColors.Surface),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(104.dp)
                .background(Brush.horizontalGradient(listOf(AppColors.AccentSoft, AppColors.Mint[3], AppColors.Ice[3]))),
        )
        CircleIconButton(
            Icons.AutoMirrored.Rounded.ArrowBack,
            stringResource(R.string.action_back),
            onBack,
            modifier = Modifier.padding(12.dp),
            surface = CircleSurface.Raised,
        )
        FavoriteHeart(saved, onToggleFavorite, Modifier.align(Alignment.TopEnd).padding(12.dp), circle = true, raised = true)
        Column(
            Modifier.fillMaxWidth().padding(top = 68.dp, bottom = AppSpacing.HeroPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AvatarSphere(match.name, size = 72.dp, photoUrl = match.avatarUrl)
            Spacer(Modifier.height(10.dp))
            Text(match.name, style = AppType.SerifName, color = AppColors.InkPrimary)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.clip(AppShapes.Pill).background(AppColors.PrimarySoft).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Verified, null, tint = AppColors.Primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.verified_technician), style = AppType.Label, color = AppColors.Primary)
            }
            if (match.isCertified || match.isPromoted) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (match.isCertified) CertifiedPill()
                    if (match.isPromoted) PromotedPill()
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NeutralSphere(Formatters.rating(match.rating), label = stringResource(R.string.stat_rating), size = 64.dp)
                NeutralSphere(match.totalReviews.toString(), label = stringResource(R.string.stat_reviews), size = 64.dp)
                // Distance is only known against a repair request (not when opened from Saved technicians)
                if (match.distanceKm >= 0) {
                    NeutralSphere(
                        String.format(java.util.Locale.US, "%.1f", match.distanceKm),
                        unit = stringResource(R.string.unit_km),
                        label = stringResource(R.string.stat_distance),
                        size = 64.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun PricingCard(match: TechnicianMatch, categoryName: String?) {
    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.pricing), horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sphere(
                Formatters.compactNumber(match.basePrice),
                AppColors.Slate[1],
                unit = stringResource(R.string.unit_rupiah),
                label = categoryName?.let { stringResource(R.string.service_label, it) },
            )
            Spacer(Modifier.width(16.dp))
            PriceBreakdown(priceFromService(match.basePrice), Modifier.weight(1f))
        }
        // Standard price + this technician's adjustments (only known when opened from a repair request)
        val pricing = match.pricing
        if (pricing != null && pricing.adjustments.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = AppColors.Hairline)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.price_how_title), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(10.dp))
            PriceBuildUp(
                standardLabel = categoryName?.let { stringResource(R.string.price_standard, it) } ?: stringResource(R.string.price_standard_plain),
                standardPrice = pricing.standardPrice,
                adjustments = pricing.adjustments,
                totalPercent = pricing.totalPercent,
                finalPrice = pricing.finalPrice,
                finalLabel = stringResource(R.string.price_technician),
            )
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.price_rounded), style = AppType.Micro, color = AppColors.InkTertiary)
        }
        val others = match.serviceCategories.filterNot { it.equals(categoryName, ignoreCase = true) }
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.also_fixes), style = AppType.Label, color = AppColors.InkSecondary)
                others.forEach { name ->
                    Spacer(Modifier.width(8.dp))
                    Text(
                        name,
                        style = AppType.Label,
                        color = AppColors.InkPrimary,
                        modifier = Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun TechnicianProfilePreview() {
    TechnicianProfileContent(PreviewData.budi, "AC", emptyList(), false, true, {}, {})
}
