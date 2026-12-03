package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "PlayBillingManager"
const val OMNIX_PRO_PRODUCT_ID = "omnix_pro_monthly"

sealed interface PlayBillingUiState {
    data object Idle : PlayBillingUiState
    data object Connecting : PlayBillingUiState
    data class ProductReady(
        val productTitle: String,
        val formattedPrice: String
    ) : PlayBillingUiState
    data class Unavailable(val reason: String) : PlayBillingUiState
    data object VerifyingOnServer : PlayBillingUiState
    data class Error(val message: String) : PlayBillingUiState
}

class PlayBillingManager(
    context: Context,
    private val onPurchaseTokenReady: (productId: String, purchaseToken: String, onVerifiedAcknowledge: () -> Unit) -> Unit,
    private val onBillingStatusMessage: (String) -> Unit
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext

    private val _uiState = MutableStateFlow<PlayBillingUiState>(PlayBillingUiState.Idle)
    val uiState: StateFlow<PlayBillingUiState> = _uiState.asStateFlow()

    private var proProductDetails: ProductDetails? = null
    private var proOfferToken: String? = null
    private var isConnected = false

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            querySubscriptionProduct()
            return
        }
        _uiState.value = PlayBillingUiState.Connecting
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        isConnected = true
                        val subSupport = billingClient.isFeatureSupported(BillingClient.FeatureType.SUBSCRIPTIONS)
                        if (subSupport.responseCode != BillingClient.BillingResponseCode.OK) {
                            _uiState.value = PlayBillingUiState.Unavailable(
                                "Google Play Subscriptions not supported on this device/account."
                            )
                            return
                        }
                        querySubscriptionProduct()
                        restorePurchases()
                    } else {
                        isConnected = false
                        _uiState.value = PlayBillingUiState.Unavailable(
                            "Play Store billing unavailable (${billingResult.debugMessage.ifBlank { "code ${billingResult.responseCode}" }})."
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isConnected = false
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "BillingClient startConnection failed", e)
            _uiState.value = PlayBillingUiState.Unavailable("Google Play Services unavailable.")
        }
    }

    private fun querySubscriptionProduct() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(OMNIX_PRO_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _uiState.value = PlayBillingUiState.Unavailable(
                    "Unable to load Play Console product '$OMNIX_PRO_PRODUCT_ID'."
                )
                return@queryProductDetailsAsync
            }
            val details = productDetailsList.firstOrNull { it.productId == OMNIX_PRO_PRODUCT_ID }
            val offer = details?.subscriptionOfferDetails?.firstOrNull()
            if (details == null || offer == null) {
                proProductDetails = null
                proOfferToken = null
                _uiState.value = PlayBillingUiState.Unavailable(
                    "Product '$OMNIX_PRO_PRODUCT_ID' is not published yet in Google Play Console."
                )
                return@queryProductDetailsAsync
            }
            proProductDetails = details
            proOfferToken = offer.offerToken
            val price = offer.pricingPhases.pricingPhaseList.firstOrNull()?.formattedPrice ?: "See Play"
            _uiState.value = PlayBillingUiState.ProductReady(
                productTitle = details.name,
                formattedPrice = price
            )
        }
    }

    fun launchSubscriptionPurchase(activity: Activity): Boolean {
        val details = proProductDetails
        val offerToken = proOfferToken
        if (!isConnected || details == null || offerToken.isNullOrBlank()) {
            onBillingStatusMessage(
                "Google Play subscription '$OMNIX_PRO_PRODUCT_ID' is not ready. Configure it in Google Play Console first."
            )
            return false
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            onBillingStatusMessage("Play Billing launch failed: ${result.debugMessage}")
            return false
        }
        return true
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchasesList(purchases)
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    handlePurchasesList(purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingStatusMessage("Purchase cancelled.")
            }
            else -> {
                _uiState.value = PlayBillingUiState.Error(
                    billingResult.debugMessage.ifBlank { "Play Billing error (${billingResult.responseCode})" }
                )
            }
        }
    }

    private fun handlePurchasesList(purchases: List<Purchase>) {
        val matched = purchases.firstOrNull { p ->
            p.products.contains(OMNIX_PRO_PRODUCT_ID) && p.purchaseState == Purchase.PurchaseState.PURCHASED
        } ?: return

        _uiState.value = PlayBillingUiState.VerifyingOnServer
        onPurchaseTokenReady(OMNIX_PRO_PRODUCT_ID, matched.purchaseToken) {
            if (!matched.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(matched.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackRes ->
                    if (ackRes.responseCode != BillingClient.BillingResponseCode.OK) {
                        Log.w(TAG, "Acknowledge warning: ${ackRes.debugMessage}")
                    }
                }
            }
        }
    }

    fun markVerificationFinished(success: Boolean, message: String? = null) {
        val details = proProductDetails
        val price = details?.subscriptionOfferDetails?.firstOrNull()
            ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        if (!success && !message.isNullOrBlank()) {
            _uiState.value = PlayBillingUiState.Error(message)
        } else if (details != null && price != null) {
            _uiState.value = PlayBillingUiState.ProductReady(details.name, price)
        } else {
            _uiState.value = PlayBillingUiState.Idle
        }
    }

    fun release() {
        try {
            if (billingClient.isReady) {
                billingClient.endConnection()
            }
        } catch (_: Exception) {
        }
    }
}
