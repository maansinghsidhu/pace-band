package com.northfield.paceband.platform

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.northfield.paceband.BuildConfig
import com.northfield.paceband.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTier {
    FREE,
    PRO,
}

enum class BillingSku(
    val productId: String,
    val title: String,
    val fallbackPrice: String,
    val isSubscription: Boolean,
) {
    MONTHLY("paceband_pro_monthly", "Monthly Pro", "$3.99/mo", true),
    YEARLY("paceband_pro_yearly", "Annual Pro (Best Value)", "$24.99/yr", true),
    LIFETIME("paceband_pro_lifetime", "Lifetime Pro Unlock", "$49.99", false),
}

data class EntitlementState(
    val tier: AppTier = AppTier.FREE,
    val hasPlayProEntitlement: Boolean = false,
    val isProPreviewEnabled: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val isBillingConnected: Boolean = false,
    val skuPrices: Map<BillingSku, String> = BillingSku.entries.associateWith { it.fallbackPrice },
    val statusMessage: String? = null,
) {
    val isPro: Boolean get() = tier == AppTier.PRO
}

interface EntitlementRepository {
    val state: StateFlow<EntitlementState>
    fun start()
    fun refreshPurchases()
    fun launchPurchase(activity: Activity, sku: BillingSku)
    fun restorePurchases()
    fun setProPreviewEnabled(enabled: Boolean)
    fun clearStatusMessage()
}

class PlayBillingEntitlementRepository(
    context: Context,
    private val prefs: PreferencesRepository,
) : EntitlementRepository, PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    @Volatile
    private var hasLocalPreviewOverride = false

    @Volatile
    private var hasOwnedSubs = false

    @Volatile
    private var hasOwnedInapp = false

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .build()

    override fun start() {
        if (BuildConfig.DEBUG) {
            scope.launch {
                val initial = prefs.getSnapshot()
                if (!hasLocalPreviewOverride) {
                    updateState { copy(isProPreviewEnabled = initial.proPreviewEnabled) }
                }
            }
        }
        connectAndQuery()
    }

    private fun connectAndQuery() {
        if (billingClient.isReady) {
            queryCatalog()
            refreshPurchases()
            return
        }
        runCatching {
            billingClient.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        val ready = result.responseCode == BillingClient.BillingResponseCode.OK
                        updateState { copy(isBillingConnected = ready) }
                        if (ready) {
                            queryCatalog()
                            refreshPurchases()
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        updateState { copy(isBillingConnected = false) }
                    }
                },
            )
        }
    }

    private fun queryCatalog() {
        queryProductsByType(
            BillingSku.entries.filter { it.isSubscription },
            BillingClient.ProductType.SUBS,
        )
        queryProductsByType(
            BillingSku.entries.filterNot { it.isSubscription },
            BillingClient.ProductType.INAPP,
        )
    }

    private fun queryProductsByType(skus: List<BillingSku>, productType: String) {
        if (skus.isEmpty() || !billingClient.isReady) return
        val productList = skus.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku.productId)
                .setProductType(productType)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val updatedPrices = _state.value.skuPrices.toMutableMap()
                detailsResult.productDetailsList.forEach { details ->
                    productDetailsMap[details.productId] = details
                    val sku = BillingSku.entries.find { it.productId == details.productId }
                    if (sku != null) {
                        val formatted = if (sku.isSubscription) {
                            details.subscriptionOfferDetails
                                ?.firstOrNull()
                                ?.pricingPhases
                                ?.pricingPhaseList
                                ?.firstOrNull()
                                ?.formattedPrice
                        } else {
                            details.oneTimePurchaseOfferDetails?.formattedPrice
                        }
                        if (!formatted.isNullOrBlank()) {
                            updatedPrices[sku] = formatted
                        }
                    }
                }
                updateState { copy(skuPrices = updatedPrices) }
            }
        }
    }

    override fun refreshPurchases() {
        if (!billingClient.isReady) return
        queryOwnedByType(BillingClient.ProductType.SUBS)
        queryOwnedByType(BillingClient.ProductType.INAPP)
    }

    private fun queryOwnedByType(productType: String) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(productType)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                reconcilePurchases(productType, purchases)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    reconcilePurchases(null, purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                updateState { copy(statusMessage = "Purchase canceled.") }
            }
            else -> {
                val msg = result.debugMessage.ifBlank { result.responseCode.toString() }
                updateState {
                    copy(statusMessage = "Play Billing unavailable ($msg).")
                }
            }
        }
    }

    private fun reconcilePurchases(productType: String?, purchases: List<Purchase>) {
        val validIds = BillingSku.entries.map { it.productId }.toSet()
        var typeHasPurchased = false
        var hasPending = false

        purchases.filter { p -> p.products.any { it in validIds } }.forEach { purchase ->
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    typeHasPurchased = true
                    acknowledgeIfNeeded(purchase)
                }
                Purchase.PurchaseState.PENDING -> hasPending = true
            }
        }

        when (productType) {
            BillingClient.ProductType.SUBS -> hasOwnedSubs = typeHasPurchased
            BillingClient.ProductType.INAPP -> hasOwnedInapp = typeHasPurchased
            else -> if (typeHasPurchased) hasOwnedInapp = true
        }
        val hasPurchased = hasOwnedSubs || hasOwnedInapp

        updateState {
            copy(
                hasPlayProEntitlement = hasPurchased,
                isPendingPurchase = hasPending,
                statusMessage = when {
                    hasPending -> "Purchase pending confirmation from Google Play."
                    hasPurchased -> "PaceBand Pro active via Google Play."
                    else -> statusMessage
                },
            )
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val ackParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(ackParams) { }
    }

    override fun launchPurchase(activity: Activity, sku: BillingSku) {
        val details = productDetailsMap[sku.productId]
        if (!billingClient.isReady || details == null) {
            updateState {
                copy(
                    statusMessage = "Play catalog unavailable. Use Pro Preview in Settings to test offline.",
                )
            }
            connectAndQuery()
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (sku.isSubscription) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                updateState { copy(statusMessage = "No active subscription offer found for ${sku.title}.") }
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    override fun restorePurchases() {
        if (!billingClient.isReady) {
            connectAndQuery()
            updateState { copy(statusMessage = "Connecting to Google Play to check purchases...") }
            return
        }
        var foundAny = false
        val subsParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val inappParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(subsParams) { subsRes, subsList ->
            val subsOk = subsRes.responseCode == BillingClient.BillingResponseCode.OK
            if (subsOk) {
                reconcilePurchases(BillingClient.ProductType.SUBS, subsList)
                if (subsList.isNotEmpty()) foundAny = true
            }
            billingClient.queryPurchasesAsync(inappParams) { inappRes, inappList ->
                val inappOk = inappRes.responseCode == BillingClient.BillingResponseCode.OK
                if (inappOk) {
                    reconcilePurchases(BillingClient.ProductType.INAPP, inappList)
                    if (inappList.isNotEmpty()) foundAny = true
                }
                if (!subsOk && !inappOk) {
                    updateState { copy(statusMessage = "Google Play Billing unavailable. Try again shortly.") }
                } else if (!foundAny) {
                    updateState { copy(statusMessage = "No active Google Play purchases found.") }
                }
            }
        }
    }

    override fun setProPreviewEnabled(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        hasLocalPreviewOverride = true
        updateState {
            copy(
                isProPreviewEnabled = enabled,
                statusMessage = if (enabled) "Pro Preview enabled." else "Returned to Free tier.",
            )
        }
        scope.launch {
            prefs.setProPreviewEnabled(enabled)
        }
    }

    override fun clearStatusMessage() {
        updateState { copy(statusMessage = null) }
    }

    private inline fun updateState(transform: EntitlementState.() -> EntitlementState) {
        _state.update { prev ->
            val next = prev.transform()
            val effectiveTier = if (next.hasPlayProEntitlement || next.isProPreviewEnabled) {
                AppTier.PRO
            } else {
                AppTier.FREE
            }
            next.copy(tier = effectiveTier)
        }
    }
}
