package com.drivebill.tahir.viewmodel

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.drivebill.tahir.R
import com.drivebill.tahir.network.OmniPayClient
import com.drivebill.tahir.pdf.QrTemplates
import kotlinx.coroutines.Dispatchers

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivebill.tahir.auth.GoogleLoopbackOAuth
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
import com.drivebill.tahir.drive.GoogleDriveFolderSyncClient
import com.drivebill.tahir.firebase.FirebaseRtdbClient
import com.drivebill.tahir.ota.DriveBillUpdater
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import com.drivebill.tahir.pdf.BillRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

    private val _uiState: MutableStateFlow<DriveBillUiState> = run {
        // Synchronously restore saved session & cached subscription so closing the app NEVER logs out!
        val savedSession = store.loadAuthSession()
        val cachedSub = store.loadCachedSubscription()
        MutableStateFlow(
            DriveBillUiState(
                signedInEmail = savedSession?.email?.ifBlank { null },
                signedInName = savedSession?.displayName.orEmpty(),
                driveAccessToken = savedSession?.accessToken?.ifBlank { null },
                subscription = cachedSub,
                db = store.loadDatabase(),
                syncLabel = store.getLastSyncLabel()
            )
        )
    }
    val uiState = _uiState.asStateFlow()

    private var lastAutoSyncAtMillis = 0L
    private var isAutoSyncRunning = false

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
            viewModelScope.launch(Dispatchers.Default) {
                val b = _uiState.value.db.business
                val payload = if (b.upiId.isNotBlank()) "upi://pay?pa=${b.upiId.trim()}&pn=${b.shopName.ifBlank { "Shop" }}" else "upi://pay?pa=merchant@upi&pn=DriveBill"
                QrTemplates.preloadAllThumbnails(b, payload)
            }
            store.loadAuthSession()?.let { session ->
                var token = session.accessToken.ifBlank { null }
                if (session.refreshToken.isNotBlank() && support.oauthClientId.isNotBlank()) {
                    val refreshed = GoogleLoopbackOAuth.refreshAccessToken(
                        support.oauthClientId,
                        support.oauthClientSecret,
                        session.refreshToken
                    )
                    if (!refreshed.isNullOrBlank()) {
                        token = refreshed
                        store.saveAuthSession(session.email, session.displayName, token, session.refreshToken)
                    }
                }
                _uiState.value = _uiState.value.copy(driveAccessToken = token)

                // Fetch latest subscription from Firebase without wiping cached LIFETIME/ACTIVE on offline errors
                val remoteSub = firebase.fetchUserSubscription(session.email, session.displayName, support.freeTrialDays)
                if (remoteSub != null) {
                    store.saveCachedSubscription(remoteSub)
                    _uiState.value = _uiState.value.copy(subscription = remoteSub)
                }

                // Auto-pull latest bills & clients from Google Drive on app startup
                if (!token.isNullOrBlank()) {
                    autoSyncFromDrive(silent = true, force = true)
                }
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
        // ALWAYS save session immediately (even if refreshToken is empty) so app never auto-logouts
        store.saveAuthSession(email, displayName, driveToken, refreshToken)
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
                ?: _uiState.value.subscription
            store.saveCachedSubscription(sub)
            _uiState.value = _uiState.value.copy(
                supportConfig = support,
                plans = plans,
                selectedPlan = plans.firstOrNull { it.badge.isNotBlank() } ?: plans.firstOrNull(),
                subscription = sub
            )
            if (driveToken != null && sub.isCurrentlyActive()) {
                val curDb = _uiState.value.db
                val localIsEmpty = curDb.customers.isEmpty() && curDb.products.isEmpty() && curDb.invoices.isEmpty()
                val remoteDb = driveSync.restoreMasterBackupFromDrive(driveToken, curDb.business.driveRootFolder)
                val remoteHasData = remoteDb != null && (remoteDb.invoices.isNotEmpty() || remoteDb.customers.isNotEmpty() || remoteDb.products.isNotEmpty())
                if (remoteHasData) {
                    val merged = mergeDatabases(curDb, remoteDb!!)
                    store.saveDatabase(merged)
                    store.markSyncedNow()
                    _uiState.value = _uiState.value.copy(
                        db = merged,
                        syncLabel = "Drive Synced",
                        toast = "Synced from Google Drive (${merged.invoices.size} bills, ${merged.customers.size} clients)"
                    )
                    if (!localIsEmpty) syncVaultToDrive(null)
                } else if (localIsEmpty) {
                    val rebuilt = driveSync.rebuildDatabaseFromDriveFolders(driveToken, curDb)
                    if (rebuilt != null) {
                        store.saveDatabase(rebuilt)
                        store.markSyncedNow()
                        _uiState.value = _uiState.value.copy(
                            db = rebuilt,
                            syncLabel = store.getLastSyncLabel(),
                            toast = "Recovered ${rebuilt.invoices.size} bills & ${rebuilt.customers.size} clients from Drive folders!"
                        )
                        syncVaultToDrive(null)
                    }
                } else {
                    syncVaultToDrive(null)
                }
            }
        }
    }

    fun activateFreeTrial() {
        val email = _uiState.value.signedInEmail ?: return
        val name = _uiState.value.signedInName
        val current = _uiState.value.subscription
        val days = _uiState.value.supportConfig.freeTrialDays.coerceAtLeast(7)
        if (current.trialUsed) {
            _uiState.value = _uiState.value.copy(toast = "Free trial already used on this account")
            return
        }
        viewModelScope.launch {
            val updated = firebase.activateFreeTrial(email, name, current, days)
            store.saveCachedSubscription(updated)
            _uiState.value = _uiState.value.copy(
                subscription = updated,
                activeOrder = null,
                toast = "$days-Day Free Trial Activated!"
            )
            syncVaultToDrive(null)
        }
    }

    fun applyReferralCode(code: String) {
        val email = _uiState.value.signedInEmail ?: return
        val name = _uiState.value.signedInName
        val current = _uiState.value.subscription
        viewModelScope.launch {
            val res = firebase.applyReferralCode(email, name, current, code)
            res.onSuccess { updated ->
                store.saveCachedSubscription(updated)
                _uiState.value = _uiState.value.copy(
                    subscription = updated,
                    toast = "Referral code applied!"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(toast = err.message ?: "Invalid referral code")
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
        val cfg = _uiState.value.supportConfig
        viewModelScope.launch {
            if (cfg.omniPayApiKey.isNotBlank()) {
                _uiState.value = _uiState.value.copy(toast = "Opening OmniPay secure checkout...")
                val res = OmniPayClient.createOrderAndPay(
                    context = getApplication(),
                    baseUrl = cfg.omniPayBaseUrl,
                    apiKey = cfg.omniPayApiKey,
                    userEmail = email,
                    amount = plan.priceInr.toDouble(),
                    planId = plan.id.ifBlank { "pro" },
                    planDays = if (plan.isLifetimePlan) 0 else plan.durationDays
                )
                res.onFailure {
                    _uiState.value = _uiState.value.copy(toast = "OmniPay error: ${it.message}")
                    return@launch
                }
                // Auto-verify polling via OmniPay (zero UTR required)
                repeat(90) {
                    delay(4_000L)
                    val unlocked = OmniPayClient.verifySubscription(cfg.omniPayBaseUrl, cfg.omniPayApiKey, email)
                    if (unlocked) {
                        val activated = _uiState.value.subscription.copy(
                            email = email,
                            displayName = name,
                            planId = plan.id,
                            planName = plan.name,
                            status = if (plan.isLifetimePlan) "LIFETIME" else "ACTIVE",
                            expiryMillis = if (plan.isLifetimePlan) 0L else System.currentTimeMillis() + plan.durationDays * 86_400_000L
                        )
                        store.saveCachedSubscription(activated)
                        _uiState.value = _uiState.value.copy(subscription = activated, activeOrder = null, toast = "Payment Verified! ${plan.name} Unlocked!")
                        showPaymentSuccessNotification(plan.name, plan.priceInr, plan.isLifetimePlan)
                        syncVaultToDrive(null)
                        return@launch
                    }
                }
                return@launch
            }
            val order = firebase.createPendingPlanOrder(email, name, plan)
            _uiState.value = _uiState.value.copy(activeOrder = order)
            repeat(60) {
                delay(4_000L)
                if (_uiState.value.activeOrder?.orderId != order.orderId) return@launch
                val fresh = firebase.fetchUserSubscription(email, name, 0)
                if (fresh != null && fresh.isCurrentlyActive()) {
                    store.saveCachedSubscription(fresh)
                    _uiState.value = _uiState.value.copy(subscription = fresh, activeOrder = null, toast = "Plan Activated!")
                    showPaymentSuccessNotification(fresh.planName.ifBlank { plan.name }, plan.priceInr, fresh.isLifetime())
                    syncVaultToDrive(null)
                    return@launch
                }
            }
        }
    }

    private fun showPaymentSuccessNotification(planName: String, amountInr: Int, isLifetime: Boolean) {
        val ctx = getApplication<Application>()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val chId = "drivebill_payment_receipts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(chId, "Payment Receipts", NotificationManager.IMPORTANCE_HIGH))
        }
        val accessText = if (isLifetime) "Lifetime Access Unlocked" else "Active Subscription Unlocked"
        val notif = NotificationCompat.Builder(ctx, chId)
            .setSmallIcon(R.drawable.ic_drivebill_logo)
            .setContentTitle("Payment Successful — $planName")
            .setContentText("Rs $amountInr verified automatically. $accessText. Thank you!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(8001, notif)
    }

    fun refreshSubscriptionNow() {
        val email = _uiState.value.signedInEmail ?: return
        val name = _uiState.value.signedInName
        val cfg = _uiState.value.supportConfig
        viewModelScope.launch {
            if (cfg.omniPayApiKey.isNotBlank()) {
                val unlocked = OmniPayClient.verifySubscription(cfg.omniPayBaseUrl, cfg.omniPayApiKey, email)
                if (unlocked) {
                    val sel = _uiState.value.selectedPlan
                    val updated = _uiState.value.subscription.copy(
                        email = email,
                        displayName = name,
                        planName = sel?.name ?: _uiState.value.subscription.planName.ifBlank { "DriveBill Pro" },
                        status = if (sel?.isLifetimePlan == true || _uiState.value.subscription.isLifetime()) "LIFETIME" else "ACTIVE",
                        expiryMillis = if (sel?.isLifetimePlan == true) 0L else maxOf(_uiState.value.subscription.expiryMillis, System.currentTimeMillis() + (sel?.durationDays ?: 30) * 86_400_000L)
                    )
                    store.saveCachedSubscription(updated)
                    _uiState.value = _uiState.value.copy(subscription = updated, activeOrder = null, toast = "OmniPay Verified — Subscription Active!")
                    showPaymentSuccessNotification(updated.planName, sel?.priceInr ?: 0, updated.isLifetime())
                    return@launch
                }
            }
            val fresh = firebase.fetchUserSubscription(email, name, 0)
            if (fresh != null) {
                store.saveCachedSubscription(fresh)
                _uiState.value = _uiState.value.copy(
                    subscription = fresh,
                    activeOrder = if (fresh.isCurrentlyActive()) null else _uiState.value.activeOrder,
                    toast = if (fresh.isCurrentlyActive()) "Subscription Active!" else "Waiting for UPI verification..."
                )
            } else {
                _uiState.value = _uiState.value.copy(toast = "Unable to reach server. Check internet.")
            }
        }
    }

    fun saveQrDesign(designId: String) {
        val updated = _uiState.value.db.business.copy(qrStandeeDesignId = designId)
        saveBusinessProfile(updated)
    }

    fun saveCustomQrPhoto(uri: Uri) {
        val ctx = getApplication<Application>()
        runCatching {
            val outFile = File(ctx.filesDir, "custom_qr_bg.jpg")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            val updated = _uiState.value.db.business.copy(
                qrStandeeDesignId = "custom_photo",
                customQrPhotoPath = outFile.absolutePath
            )
            saveBusinessProfile(updated)
            _uiState.value = _uiState.value.copy(toast = "Custom QR background photo saved!")
        }.onFailure {
            _uiState.value = _uiState.value.copy(toast = "Failed to load photo")
        }
    }

    fun saveBusinessProfile(profile: BusinessProfile) {
        com.drivebill.tahir.service.DueReminderReceiver.scheduleDailyCheck(getApplication())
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

    fun editClientFolder(customer: Customer, newName: String, newPhone: String, newAddress: String) {
        val cur = _uiState.value.db
        val newFolder = newName.replace(Regex("[^A-Za-z0-9_ -]"), "").trim().replace(" ", "_").ifBlank { customer.folderName }
        val updatedCustomers = cur.customers.map {
            if (it.id == customer.id) it.copy(name = newName, phone = newPhone, address = newAddress, folderName = newFolder) else it
        }
        val updatedInvoices = cur.invoices.map { inv ->
            if (inv.customerId == customer.id) {
                inv.copy(customerName = newName, customerPhone = newPhone, folderPath = "/Regular_Clients/$newFolder")
            } else inv
        }
        val updatedDb = cur.copy(customers = updatedCustomers, invoices = updatedInvoices)
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Client updated & Drive folder synced")
        viewModelScope.launch {
            val token = _uiState.value.driveAccessToken ?: return@launch
            runCatching { driveSync.renameClientFolder(token, updatedDb.business.driveRootFolder, customer.folderName, newFolder) }
            runCatching { driveSync.syncFullVaultAndInvoice(token, updatedDb, null) }
        }
    }

    fun deleteClientFolder(customer: Customer) {
        val cur = _uiState.value.db
        val updatedDb = cur.copy(
            customers = cur.customers.filterNot { it.id == customer.id },
            invoices = cur.invoices.filterNot { it.customerId == customer.id }
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Client & Drive folder deleted")
        val removedInvIds = cur.invoices.filter { it.customerId == customer.id }.map { it.id }.toSet()
        viewModelScope.launch {
            val token = _uiState.value.driveAccessToken ?: return@launch
            runCatching { driveSync.deleteClientFolder(token, updatedDb.business.driveRootFolder, customer.folderName) }
        }
        syncVaultToDrive(null, removedInvoiceIds = removedInvIds, removedCustomerIds = setOf(customer.id))
    }

    fun addProduct(product: Product) {
        val updated = _uiState.value.db.copy(products = _uiState.value.db.products + product, lastUpdatedMillis = System.currentTimeMillis())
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
        payMode: String,
        editingInvoice: Invoice? = null
    ) {
        val cur = _uiState.value.db
        val today = editingInvoice?.date ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val invNumber = editingInvoice?.number ?: "${cur.business.invoicePrefix}${cur.business.nextInvoiceNumber}"
        val subtotal = items.sumOf { it.sellingPrice * it.qty }
        val gst = if (isGst) items.sumOf { (it.sellingPrice * it.qty) * (it.gstRate / 100.0) } else 0.0
        val total = subtotal + gst
        val paid = if (payMode == "Due") 0.0 else total
        val folderPath = if (isWalkIn) "/WalkIn_Direct_Bills" else "/Regular_Clients/${customer?.folderName ?: "Client"}"
        val targetPhone = if (isWalkIn) walkInPhone else (customer?.phone ?: "")
        val targetName = if (isWalkIn) walkInName.ifBlank { "Walk-In Customer" } else (customer?.name ?: "Client")

        val invoice = Invoice(
            id = editingInvoice?.id ?: "inv_${System.currentTimeMillis()}",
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
            payMode = payMode,
            createdAtMillis = editingInvoice?.createdAtMillis ?: System.currentTimeMillis()
        )

        val updatedProducts = cur.products.map { p ->
            val prevQty = editingInvoice?.items?.filter { it.productId == p.id }?.sumOf { it.qty } ?: 0
            val newQty = items.filter { it.productId == p.id }.sumOf { it.qty }
            val delta = newQty - prevQty
            if (delta != 0) p.copy(stock = (p.stock - delta).coerceAtLeast(0)) else p
        }
        val updatedInvoices = if (editingInvoice != null) {
            cur.invoices.map { if (it.id == editingInvoice.id) invoice else it }
        } else {
            cur.invoices + invoice
        }
        val updatedDb = cur.copy(
            business = if (editingInvoice == null) cur.business.copy(nextInvoiceNumber = cur.business.nextInvoiceNumber + 1) else cur.business,
            products = updatedProducts,
            invoices = updatedInvoices,
            lastUpdatedMillis = System.currentTimeMillis()
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(
            db = updatedDb,
            toast = if (editingInvoice != null) "Invoice $invNumber updated" else "Saved to $folderPath"
        )
        syncVaultToDrive(invoice)

        // Report verified bill progress for Referral Anti-Cheat system
        val email = _uiState.value.signedInEmail
        if (email != null && _uiState.value.subscription.referredByEmailKey.isNotBlank()) {
            viewModelScope.launch {
                firebase.reportBillCreatedForReferral(
                    myEmail = email,
                    myName = _uiState.value.signedInName,
                    mySub = _uiState.value.subscription,
                    totalBills = updatedDb.invoices.size,
                    config = _uiState.value.supportConfig
                )
            }
        }

        renderAndSendInvoice(updatedDb.business, invoice, format)
    }

    fun deleteBill(invoice: Invoice) {
        val cur = _uiState.value.db
        val restoredProducts = cur.products.map { p ->
            val restoreQty = invoice.items.filter { it.productId == p.id }.sumOf { it.qty }
            if (restoreQty > 0) p.copy(stock = p.stock + restoreQty) else p
        }
        val updatedDb = cur.copy(
            products = restoredProducts,
            invoices = cur.invoices.filterNot { it.id == invoice.id },
            lastUpdatedMillis = System.currentTimeMillis()
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Bill ${invoice.number} deleted from App & Drive")
        viewModelScope.launch {
            val token = _uiState.value.driveAccessToken ?: return@launch
            runCatching { driveSync.deleteBillFile(token, updatedDb.business.driveRootFolder, invoice) }
        }
        syncVaultToDrive(null, removedInvoiceIds = setOf(invoice.id))
    }


    fun sendDueReminderForClient(customer: Customer) {
        val cur = _uiState.value.db
        val due = cur.invoices.filter { it.customerId == customer.id }.sumOf { it.dueAmount }
        if (due <= 0.01 || customer.phone.isBlank()) return
        val msg = cur.business.formatDueReminder(customer.name, due)
        UpiAndWhatsAppHelper.sendDueReminderWhatsApp(getApplication(), customer.phone, msg)
        val updatedDb = cur.copy(
            customers = cur.customers.map {
                if (it.id == customer.id) it.copy(lastReminderMillis = System.currentTimeMillis()) else it
            }
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Reminder sent to ${customer.name}")
        syncVaultToDrive(null)
    }

    fun sendAllDueRemindersQueue() {
        val cur = _uiState.value.db
        val now = System.currentTimeMillis()
        val intervalDays = cur.business.dueReminderIntervalDays.coerceAtLeast(1)
        val intervalMs = intervalDays * 86_400_000L
        val targets = cur.customers.filter { c ->
            val due = cur.invoices.filter { it.customerId == c.id }.sumOf { it.dueAmount }
            due > 0.01 && c.phone.isNotBlank() && (now - c.lastReminderMillis) >= intervalMs
        }
        if (targets.isEmpty()) {
            _uiState.value = _uiState.value.copy(toast = "No clients due for $intervalDays-day reminder right now")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(toast = "Sending ${targets.size} due reminders one by one...")
            targets.forEachIndexed { idx, cust ->
                sendDueReminderForClient(cust)
                if (idx < targets.lastIndex) delay(4_500L)
            }
        }
    }

    fun markBillPaid(invoice: Invoice, payMode: String = "Cash") {
        val cur = _uiState.value.db
        val settled = invoice.copy(paid = invoice.total, payMode = payMode)
        val updatedDb = cur.copy(
            invoices = cur.invoices.map { if (it.id == invoice.id) settled else it }
        )
        store.saveDatabase(updatedDb)
        _uiState.value = _uiState.value.copy(db = updatedDb, toast = "Invoice ${invoice.number} marked Paid ($payMode)")
        syncVaultToDrive(settled)
    }

        fun reSendBill(invoice: Invoice, format: String) {
        renderAndSendInvoice(_uiState.value.db.business, invoice, format)
    }

    private fun renderAndSendInvoice(business: BusinessProfile, invoice: Invoice, format: String) {
        val ctx = getApplication<Application>()
        val ext = if (format == "IMAGE") "png" else "pdf"
        val mime = if (format == "IMAGE") "image/png" else "application/pdf"
        val outFile = File(store.exportsDir, "${invoice.number}.$ext")
        if (format == "IMAGE") {
            BillRenderer.generateHdImage(outFile, business, invoice)
        } else {
            BillRenderer.generatePdf(outFile, business, invoice)
        }
        val caption = "Invoice ${invoice.number} from ${business.shopName} · Total ₹${"%.2f".format(invoice.total)}"
        UpiAndWhatsAppHelper.sendFileToCustomerWhatsApp(ctx, invoice.customerPhone, outFile, mime, caption)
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
            val (_, msg) = DriveBillUpdater.downloadAndInstallApk(getApplication(), url)
            _uiState.value = _uiState.value.copy(toast = msg)
        }
    }


    fun autoSyncFromDrive(silent: Boolean = true, force: Boolean = false) {
        val state = _uiState.value
        val email = state.signedInEmail ?: return
        if (!state.subscription.isCurrentlyActive()) return
        val now = System.currentTimeMillis()
        if (!force && (isAutoSyncRunning || now - lastAutoSyncAtMillis < 15_000L)) return
        if (isAutoSyncRunning) return
        isAutoSyncRunning = true
        lastAutoSyncAtMillis = now

        viewModelScope.launch {
            try {
                var token = _uiState.value.driveAccessToken
                val session = store.loadAuthSession()
                val support = _uiState.value.supportConfig
                if ((token.isNullOrBlank() || force) && session != null && session.refreshToken.isNotBlank() && support.oauthClientId.isNotBlank()) {
                    val refreshed = GoogleLoopbackOAuth.refreshAccessToken(
                        support.oauthClientId,
                        support.oauthClientSecret,
                        session.refreshToken
                    )
                    if (!refreshed.isNullOrBlank()) {
                        token = refreshed
                        store.saveAuthSession(session.email, session.displayName, refreshed, session.refreshToken)
                        _uiState.value = _uiState.value.copy(driveAccessToken = refreshed)
                    }
                }
                if (token.isNullOrBlank()) return@launch

                val curDb = _uiState.value.db
                val localIsEmpty = curDb.customers.isEmpty() && curDb.products.isEmpty() && curDb.invoices.isEmpty()
                val remoteDb = driveSync.restoreMasterBackupFromDrive(token, curDb.business.driveRootFolder)
                val remoteHasData = remoteDb != null && (remoteDb.invoices.isNotEmpty() || remoteDb.customers.isNotEmpty() || remoteDb.products.isNotEmpty())

                if (remoteHasData) {
                    val merged = mergeDatabases(curDb, remoteDb!!)
                    val changed = merged.invoices != curDb.invoices ||
                        merged.customers != curDb.customers ||
                        merged.products != curDb.products ||
                        merged.business != curDb.business
                    if (changed) {
                        store.saveDatabase(merged)
                        store.markSyncedNow()
                        _uiState.value = _uiState.value.copy(
                            db = merged,
                            syncLabel = "Drive Synced",
                            toast = if (!silent || localIsEmpty) "Auto-synced ${merged.invoices.size} bills & ${merged.customers.size} clients from Drive" else null
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(syncLabel = "Drive Synced")
                    }
                } else if (localIsEmpty) {
                    val rebuilt = driveSync.rebuildDatabaseFromDriveFolders(token, curDb)
                    if (rebuilt != null) {
                        store.saveDatabase(rebuilt)
                        store.markSyncedNow()
                        _uiState.value = _uiState.value.copy(
                            db = rebuilt,
                            syncLabel = "Drive Synced",
                            toast = "Recovered ${rebuilt.invoices.size} bills & ${rebuilt.customers.size} clients from Drive!"
                        )
                        syncVaultToDrive(null)
                    }
                }
            } finally {
                isAutoSyncRunning = false
            }
        }
    }

    fun restoreAllFromDrive() {
        val token = _uiState.value.driveAccessToken
        if (token.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(toast = "Sign in with Google first to restore from Drive")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(toast = "Scanning Google Drive folders...")
            val curDb = _uiState.value.db
            val rebuilt = driveSync.rebuildDatabaseFromDriveFolders(token, curDb)
                ?: driveSync.restoreMasterBackupFromDrive(token, curDb.business.driveRootFolder)
            if (rebuilt != null) {
                store.saveDatabase(rebuilt)
                store.markSyncedNow()
                _uiState.value = _uiState.value.copy(
                    db = rebuilt,
                    syncLabel = store.getLastSyncLabel(),
                    toast = "Recovered ${rebuilt.invoices.size} bills & ${rebuilt.customers.size} clients!"
                )
                syncVaultToDrive(null)
            } else {
                _uiState.value = _uiState.value.copy(toast = "No bill files found in DriveBill_Data folders")
            }
        }
    }

    fun cleanLocalAndDriveCache() {
        val count = store.clearExportsCache()
        _uiState.value = _uiState.value.copy(toast = "Cleared $count temporary bill files")
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toast = null)
    }

    private fun mergeDatabases(
        local: DriveBillDatabase,
        remote: DriveBillDatabase,
        removedInvoiceIds: Set<String> = emptySet(),
        removedCustomerIds: Set<String> = emptySet(),
        removedProductIds: Set<String> = emptySet()
    ): DriveBillDatabase {
        // 1. Invoices: union by id (fallback number+timestamp), keep higher paid amount or newer record
        val invMap = LinkedHashMap<String, Invoice>()
        for (inv in (remote.invoices + local.invoices)) {
            if (inv.id in removedInvoiceIds || inv.customerId in removedCustomerIds) continue
            val key = inv.id.ifBlank { "${inv.number}_${inv.createdAtMillis}" }
            val existing = invMap[key]
            invMap[key] = when {
                existing == null -> inv
                inv.paid > existing.paid + 0.01 -> inv
                existing.paid > inv.paid + 0.01 -> existing
                local.lastUpdatedMillis >= remote.lastUpdatedMillis && inv === local.invoices.find { it.id == inv.id } -> inv
                else -> existing
            }
        }
        val mergedInvoices = invMap.values.sortedByDescending { it.createdAtMillis }

        // 2. Customers: union by id, dedupe by normalized name+phone
        val custMap = LinkedHashMap<String, Customer>()
        val custSigToKey = HashMap<String, String>()
        for (c in (remote.customers + local.customers)) {
            if (c.id in removedCustomerIds) continue
            val sig = "${c.name.trim().lowercase()}|${c.phone.filter { it.isDigit() }}"
            val existingKey = if (c.id.isNotBlank() && custMap.containsKey(c.id)) c.id else custSigToKey[sig]
            if (existingKey == null) {
                val key = c.id.ifBlank { sig }
                custMap[key] = c
                if (sig != "|") custSigToKey[sig] = key
            } else {
                val prev = custMap[existingKey]!!
                custMap[existingKey] = prev.copy(
                    phone = prev.phone.ifBlank { c.phone },
                    address = prev.address.ifBlank { c.address },
                    folderName = prev.folderName.ifBlank { c.folderName },
                    lastReminderMillis = maxOf(prev.lastReminderMillis, c.lastReminderMillis)
                )
            }
        }
        val mergedCustomers = custMap.values.sortedBy { it.name.lowercase() }

        // 3. Products: union by id (fallback lowercase name), prefer newer DB's record
        val prodMap = LinkedHashMap<String, Product>()
        val firstList = if (local.lastUpdatedMillis >= remote.lastUpdatedMillis) remote.products else local.products
        val secondList = if (local.lastUpdatedMillis >= remote.lastUpdatedMillis) local.products else remote.products
        for (p in (firstList + secondList)) {
            if (p.id in removedProductIds) continue
            val key = p.id.ifBlank { p.name.trim().lowercase() }
            prodMap[key] = p
        }
        val mergedProducts = prodMap.values.sortedBy { it.name.lowercase() }

        // 4. BusinessProfile: prefer newer while never wiping non-blank fields
        val newerBiz = if (local.lastUpdatedMillis >= remote.lastUpdatedMillis) local.business else remote.business
        val olderBiz = if (local.lastUpdatedMillis >= remote.lastUpdatedMillis) remote.business else local.business
        val mergedBiz = newerBiz.copy(
            phone = newerBiz.phone.ifBlank { olderBiz.phone },
            gstin = newerBiz.gstin.ifBlank { olderBiz.gstin },
            address = newerBiz.address.ifBlank { olderBiz.address },
            upiId = newerBiz.upiId.ifBlank { olderBiz.upiId },
            paymentQrUrl = newerBiz.paymentQrUrl.ifBlank { olderBiz.paymentQrUrl },
            logoPath = newerBiz.logoPath ?: olderBiz.logoPath,
            signaturePath = newerBiz.signaturePath ?: olderBiz.signaturePath,
            nextInvoiceNumber = maxOf(local.business.nextInvoiceNumber, remote.business.nextInvoiceNumber)
        )

        return DriveBillDatabase(
            business = mergedBiz,
            customers = mergedCustomers,
            products = mergedProducts,
            invoices = mergedInvoices,
            lastUpdatedMillis = maxOf(local.lastUpdatedMillis, remote.lastUpdatedMillis, System.currentTimeMillis())
        )
    }

    private fun syncVaultToDrive(
        latestInvoice: Invoice?,
        removedInvoiceIds: Set<String> = emptySet(),
        removedCustomerIds: Set<String> = emptySet(),
        removedProductIds: Set<String> = emptySet()
    ) {
        val token = _uiState.value.driveAccessToken ?: return
        val snapshot = _uiState.value.db
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(syncLabel = "Syncing...")
            val mergedSnapshot = runCatching {
                val remoteDb = driveSync.restoreMasterBackupFromDrive(token, snapshot.business.driveRootFolder)
                if (remoteDb != null) {
                    mergeDatabases(snapshot, remoteDb, removedInvoiceIds, removedCustomerIds, removedProductIds)
                } else {
                    snapshot
                }
            }.getOrDefault(snapshot)

            if (mergedSnapshot.invoices.size != snapshot.invoices.size ||
                mergedSnapshot.customers.size != snapshot.customers.size ||
                mergedSnapshot.products.size != snapshot.products.size
            ) {
                store.saveDatabase(mergedSnapshot)
                _uiState.value = _uiState.value.copy(db = mergedSnapshot)
            }

            val ok = runCatching { driveSync.syncFullVaultAndInvoice(token, mergedSnapshot, latestInvoice) }.getOrDefault(false)
            if (ok) {
                store.markSyncedNow()
                _uiState.value = _uiState.value.copy(syncLabel = "Drive Synced")
            } else {
                _uiState.value = _uiState.value.copy(syncLabel = "Local Saved")
            }
        }
    }
}
