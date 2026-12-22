package com.drivebill.tahir.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.Customer
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.data.InvoiceLineItem
import com.drivebill.tahir.data.LocalVaultStore
import com.drivebill.tahir.data.OtaReleaseInfo
import com.drivebill.tahir.data.PendingPayment
import com.drivebill.tahir.data.Product
import com.drivebill.tahir.data.SubscriptionPlan
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.data.UserSubscription
import com.drivebill.tahir.auth.GoogleLoopbackOAuth
import com.drivebill.tahir.drive.GoogleDriveFolderSyncClient
import com.drivebill.tahir.firebase.FirebaseRtdbClient
import com.drivebill.tahir.ota.DriveBillUpdater
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import com.drivebill.tahir.pdf.BillRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DriveBillUiState(
    val signedInEmail: String? = null,
    val signedInName: String = "",
    val driveAccessToken: String? = null,
    val loginError: String? = null,
    val subscription: UserSubscription = UserSubscription(),
    val plans: List<SubscriptionPlan> = emptyList(),
    val selectedPlan: SubscriptionPlan? = null,
    val activeOrder: PendingPayment? = null,
    val supportConfig: SupportConfig = SupportConfig(),
    val db: DriveBillDatabase = DriveBillDatabase(),
    val syncLabel: String = "Local Ready",
    val otaInfo: OtaReleaseInfo = OtaReleaseInfo(),
    val toast: String? = null
)

class DriveBillViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalVaultStore(application)
    private val firebase = FirebaseRtdbClient()
    private val driveSync = GoogleDriveFolderSyncClient()

    private val _uiState = MutableStateFlow(DriveBillUiState(db = store.loadDatabase(), syncLabel = store.getLastSyncLabel()))
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val support = firebase.fetchSupportConfig()
            val plans = firebase.fetchDynamicPlans()
            val ota = DriveBillUpdater.checkForUpdate()
            _uiState.value = _uiState.value.copy(
                supportConfig = support,
                plans = plans,
                selectedPlan = plans.firstOrNull { it.badge.isNotBlank() } ?: plans.firstOrNull(),
                otaInfo = ota
            )
            store.loadAuthSession()?.let { (savedEmail, savedName, savedRefresh) ->
                val freshToken = GoogleLoopbackOAuth.refreshAccessToken(support.oauthClientId, support.oauthClientSecret, savedRefresh)
                onGoogleSignedIn(savedEmail, savedName, freshToken, savedRefresh)
            }
        }
    }

    fun startZeroSha1GoogleSignIn() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loginError = null)
            val support = firebase.fetchSupportConfig()
            _uiState.value = _uiState.value.copy(supportConfig = support)
            val res = GoogleLoopbackOAuth.signInWithBrowser(
                context = getApplication(),
                clientId = support.oauthClientId,
                clientSecret = support.oauthClientSecret
            )
            res.onSuccess { auth ->
                onGoogleSignedIn(auth.email, auth.displayName, auth.accessToken, auth.refreshToken)
            }.onFailure { err ->
                setLoginError(err.message ?: "Google Sign-In failed. Please try again.")
            }
        }
    }

    fun setLoginError(msg: String) {
        _uiState.value = _uiState.value.copy(loginError = msg)
    }

    fun onGoogleSignedIn(email: String, displayName: String, driveToken: String?, refreshToken: String = "") {
        if (refreshToken.isNotBlank()) store.saveAuthSession(email, displayName, refreshToken)
        _uiState.value = _uiState.value.copy(
            signedInEmail = email,
            signedInName = displayName,
            driveAccessToken = driveToken,
            loginError = null
        )
        viewModelScope.launch {
            val support = firebase.fetchSupportConfig()
            val plans = firebase.fetchDynamicPlans()
            val sub = firebase.fetchUserSubscription(email, displayName, support.freeTrialDays)
            _uiState.value = _uiState.value.copy(
                supportConfig = support,
                plans = plans,
                selectedPlan = plans.firstOrNull { it.badge.isNotBlank() } ?: plans.firstOrNull(),
                subscription = sub
            )
            if (driveToken != null && sub.isCurrentlyActive()) {
                syncVaultToDrive(null)
            }
        }
    }

    fun signOut() {
        store.clearAuthSession()
        _uiState.value = _uiState.value.copy(
            signedInEmail = null,
            driveAccessToken = null,
            activeOrder = null,
            subscription = UserSubscription()
        )
    }

    fun selectPlan(plan: SubscriptionPlan) {
        _uiState.value = _uiState.value.copy(selectedPlan = plan, activeOrder = null)
    }

    fun generatePlanQr(plan: SubscriptionPlan) {
        val email = _uiState.value.signedInEmail ?: return
        val name = _uiState.value.signedInName
        viewModelScope.launch {
            val order = firebase.createPendingPlanOrder(email, name, plan)
            _uiState.value = _uiState.value.copy(activeOrder = order)
            // Poll Firebase automatically every 4 seconds for instant auto-activation
            repeat(45) {
                delay(4_000L)
                if (_uiState.value.activeOrder?.orderId != order.orderId) return@launch
                val fresh = firebase.fetchUserSubscription(email, name, 0)
                if (fresh.isCurrentlyActive()) {
                    _uiState.value = _uiState.value.copy(subscription = fresh, activeOrder = null, toast = "Plan Activated!")
                    syncVaultToDrive(null)
                    return@launch
                }
            }
        }
    }

    fun refreshSubscriptionNow() {
        val email = _uiState.value.signedInEmail ?: return
        val name = _uiState.value.signedInName
        viewModelScope.launch {
            val fresh = firebase.fetchUserSubscription(email, name, 0)
            _uiState.value = _uiState.value.copy(
                subscription = fresh,
                activeOrder = if (fresh.isCurrentlyActive()) null else _uiState.value.activeOrder,
                toast = if (fresh.isCurrentlyActive()) "Subscription Active!" else "Waiting for UPI verification..."
            )
        }
    }

    fun saveBusinessProfile(profile: BusinessProfile) {
        val updated = _uiState.value.db.copy(business = profile)
        store.saveDatabase(updated)
        _uiState.value = _uiState.value.copy(db = updated, toast = "Shop settings saved")
        syncVaultToDrive(null)
    }

    fun saveShopLogo(uri: Uri) {
        val file = store.saveImageFromUri(uri, "shop_logo") ?: return
        saveBusinessProfile(_uiState.value.db.business.copy(logoPath = file.absolutePath))
    }

    fun saveShopSignature(uri: Uri) {
        val file = store.saveImageFromUri(uri, "shop_sign") ?: return
        saveBusinessProfile(_uiState.value.db.business.copy(signaturePath = file.absolutePath))
    }

    fun addClientFolder(name: String, phone: String, address: String) {
        val folderName = name.replace(Regex("[^A-Za-z0-9_ -]"), "").trim().replace(" ", "_").ifBlank { "Client_${System.currentTimeMillis()}" }
        val newClient = Customer("cust_${System.currentTimeMillis()}", name, phone, address, folderName)
        val updated = _uiState.value.db.copy(customers = _uiState.value.db.customers + newClient)
        store.saveDatabase(updated)
        _uiState.value = _uiState.value.copy(db = updated, toast = "Folder /Regular_Clients/$folderName created")
        viewModelScope.launch {
            val token = _uiState.value.driveAccessToken ?: return@launch
            driveSync.ensureClientFolder(token, updated.business.driveRootFolder, folderName)
            driveSync.syncFullVaultAndInvoice(token, updated, null)
        }
    }

    fun addProduct(product: Product) {
        val updated = _uiState.value.db.copy(products = _uiState.value.db.products + product)
        store.saveDatabase(updated)
        _uiState.value = _uiState.value.copy(db = updated, toast = "${product.name} added to stock")
        syncVaultToDrive(null)
    }

    fun createAndSendBill(
        isWalkIn: Boolean,
        customer: Customer?,
        walkInName: String,
        walkInPhone: String,
        items: List<InvoiceLineItem>,
        isGst: Boolean,
        branded: Boolean,
        format: String,
        payMode: String
    ) {
        val cur = _uiState.value.db
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val invNumber = "${cur.business.invoicePrefix}${cur.business.nextInvoiceNumber}"
        val subtotal = items.sumOf { it.sellingPrice * it.qty }
        val gst = if (isGst) items.sumOf { (it.sellingPrice * it.qty) * (it.gstRate / 100.0) } else 0.0
        val total = subtotal + gst
        val paid = if (payMode == "Due") 0.0 else total
        val folderPath = if (isWalkIn) "/WalkIn_Direct_Bills" else "/Regular_Clients/${customer?.folderName ?: "Client"}"
        val targetPhone = if (isWalkIn) walkInPhone else (customer?.phone ?: "")
        val targetName = if (isWalkIn) walkInName.ifBlank { "Walk-In Customer" } else (customer?.name ?: "Client")

        val invoice = Invoice(
            id = "inv_${System.currentTimeMillis()}",
            number = invNumber,
            date = today,
            isWalkIn = isWalkIn,
            customerId = customer?.id ?: "",
            customerName = targetName,
            customerPhone = targetPhone,
            folderPath = folderPath,
            items = items,
            isGstBill = isGst,
            brandedStyle = branded,
            subtotal = subtotal,
            gstAmount = gst,
            total = total,
            paid = paid,
            payMode = payMode
        )

        val updatedProducts = cur.products.map { p ->
            val soldQty = items.filter { it.productId == p.id }.sumOf { it.qty }
            if (soldQty > 0) p.copy(stock = (p.stock - soldQty).coerceAtLeast(0)) else p
        }
        val updatedDb = cur.copy(
            business = cur.business.copy(nextInvoiceNumber = cur.business.nextInvoiceNumber + 1),
            products = updatedProducts,
            invoices = cur.invoices + invoice
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Saved to $folderPath")
        syncVaultToDrive(invoice)

        val ctx = getApplication<Application>()
        val ext = if (format == "IMAGE") "png" else "pdf"
        val mime = if (format == "IMAGE") "image/png" else "application/pdf"
        val outFile = File(store.exportsDir, "${invNumber}.$ext")
        if (format == "IMAGE") {
            BillRenderer.generateHdImage(outFile, updatedDb.business, invoice)
        } else {
            BillRenderer.generatePdf(outFile, updatedDb.business, invoice)
        }
        val caption = "Invoice $invNumber from ${updatedDb.business.shopName} · Total Rs ${"%.2f".format(total)}"
        UpiAndWhatsAppHelper.sendFileToCustomerWhatsApp(ctx, targetPhone, outFile, mime, caption)
    }

    fun checkOta() {
        viewModelScope.launch {
            val info = DriveBillUpdater.checkForUpdate()
            _uiState.value = _uiState.value.copy(
                otaInfo = info,
                toast = if (info.hasUpdate) "Update v${info.tagName} ready!" else "You are on the latest version"
            )
        }
    }

    fun installOta(url: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(toast = "Downloading update APK...")
            val ok = DriveBillUpdater.downloadAndInstallApk(getApplication(), url)
            if (!ok) _uiState.value = _uiState.value.copy(toast = "Update download failed")
        }
    }

    fun cleanLocalAndDriveCache() {
        val count = store.clearExportsCache()
        _uiState.value = _uiState.value.copy(toast = "Cleared $count temporary bill files")
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toast = null)
    }

    private fun syncVaultToDrive(latestInvoice: Invoice?) {
        val token = _uiState.value.driveAccessToken ?: return
        val snapshot = _uiState.value.db
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(syncLabel = "Syncing...")
            val ok = runCatching { driveSync.syncFullVaultAndInvoice(token, snapshot, latestInvoice) }.getOrDefault(false)
            if (ok) {
                store.markSyncedNow()
                _uiState.value = _uiState.value.copy(syncLabel = "Drive Synced")
            } else {
                _uiState.value = _uiState.value.copy(syncLabel = "Local Saved")
            }
        }
    }
}
