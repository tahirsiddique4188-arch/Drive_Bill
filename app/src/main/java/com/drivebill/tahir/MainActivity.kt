package com.drivebill.tahir

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.drivebill.tahir.data.Customer
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.data.InvoiceLineItem
import com.drivebill.tahir.security.DriveBillIntegrityGuard
import com.drivebill.tahir.service.DueReminderReceiver
import com.drivebill.tahir.ui.screens.BillingScreen
import com.drivebill.tahir.ui.screens.ClientsScreen
import com.drivebill.tahir.ui.screens.DashboardScreen
import com.drivebill.tahir.ui.screens.LoginScreen
import com.drivebill.tahir.ui.screens.SettingsScreen
import com.drivebill.tahir.ui.screens.StockScreen
import com.drivebill.tahir.ui.screens.SubscriptionScreen
import com.drivebill.tahir.ui.screens.ToolsScreen
import com.drivebill.tahir.ui.theme.DriveBillTheme
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechSurface
import com.drivebill.tahir.viewmodel.DriveBillViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: DriveBillViewModel by viewModels()

    private val logoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveShopLogo(uri)
    }

    private val signPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveShopSignature(uri)
    }

    private val customQrPhotoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveCustomQrPhoto(uri)
    }

    override fun onResume() {
        super.onResume()
        viewModel.autoSyncFromDrive(silent = true)
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(DueReminderReceiver.EXTRA_AUTO_SEND_QUEUE, false)) {
            viewModel.sendAllDueRemindersQueue()
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!DriveBillIntegrityGuard.verify(this)) {
            finishAffinity()
            return
        }

        DueReminderReceiver.scheduleDailyCheck(this)
        if (intent?.getBooleanExtra(DueReminderReceiver.EXTRA_AUTO_SEND_QUEUE, false) == true) {
            viewModel.sendAllDueRemindersQueue()
        }

        setContent {
            DriveBillTheme {
                val state by viewModel.uiState.collectAsState()
                var currentTab by remember { mutableIntStateOf(0) }
                var billingClient by remember { mutableStateOf<Customer?>(null) }
                var editingInvoice by remember { mutableStateOf<Invoice?>(null) }
                var showTools by remember { mutableStateOf(false) }

                LaunchedEffect(state.toast) {
                    state.toast?.let {
                        Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                        viewModel.clearToast()
                    }
                }

                // Step 1: Google Login (persisted — zero auto-logout)
                if (state.signedInEmail == null) {
                    LoginScreen(
                        errorMessage = state.loginError,
                        supportConfig = state.supportConfig,
                        onGoogleSignIn = { viewModel.startZeroSha1GoogleSignIn() }
                    )
                    return@DriveBillTheme
                }

                // Step 2: Active Subscription / Free Trial / Dynamic UPI Paywall
                if (!state.subscription.isCurrentlyActive()) {
                    SubscriptionScreen(
                        userEmail = state.signedInEmail ?: "",
                        subscription = state.subscription,
                        plans = state.plans,
                        selectedPlan = state.selectedPlan,
                        activeOrder = state.activeOrder,
                        supportConfig = state.supportConfig,
                        onSelectPlan = { viewModel.selectPlan(it) },
                        onGenerateQr = { viewModel.generatePlanQr(it) },
                        onStartFreeTrial = { viewModel.activateFreeTrial() },
                        onApplyReferral = { viewModel.applyReferralCode(it) },
                        onRefreshStatus = { viewModel.refreshSubscriptionNow() },
                        onSignOut = { viewModel.signOut() }
                    )
                    return@DriveBillTheme
                }

                // Optional Full-Screen Tools Studio
                if (showTools) {
                    ToolsScreen(
                        business = state.db.business,
                        latestInvoice = state.db.invoices.firstOrNull(),
                        onBack = { showTools = false },
                        onSaveQrDesign = { viewModel.saveQrDesign(it) },
                        onPickCustomQrPhoto = { customQrPhotoPicker.launch("image/*") }
                    )
                    return@DriveBillTheme
                }

                // Step 3: Main DriveBill Pro App
                Scaffold(
                    floatingActionButton = {
                        if (currentTab != 2) {
                            FloatingActionButton(
                                onClick = { billingClient = null; editingInvoice = null; currentTab = 2 },
                                containerColor = FintechCobalt,
                                contentColor = Color.White
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "New Bill")
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(containerColor = FintechSurface) {
                            NavigationBarItem(selected = currentTab == 0, onClick = { currentTab = 0 }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                            NavigationBarItem(selected = currentTab == 1, onClick = { currentTab = 1 }, icon = { Icon(Icons.Rounded.FolderShared, null) }, label = { Text("Clients") })
                            NavigationBarItem(selected = currentTab == 2, onClick = { currentTab = 2 }, icon = { Icon(Icons.Rounded.Add, null) }, label = { Text("Bill") })
                            NavigationBarItem(selected = currentTab == 3, onClick = { currentTab = 3 }, icon = { Icon(Icons.Rounded.Inventory2, null) }, label = { Text("Stock") })
                            NavigationBarItem(selected = currentTab == 4, onClick = { currentTab = 4 }, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") })
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (currentTab) {
                            0 -> DashboardScreen(
                                db = state.db,
                                subscription = state.subscription,
                                syncStatus = state.syncLabel,
                                onOpenWalkInBill = { billingClient = null; editingInvoice = null; currentTab = 2 },
                                onOpenClientBill = { currentTab = 1 },
                                onOpenStock = { currentTab = 3 },
                                onOpenSettings = { currentTab = 4 },
                                onEditBill = { inv -> editingInvoice = inv; currentTab = 2 },
                                onDeleteBill = { inv -> viewModel.deleteBill(inv) },
                                onReSendBill = { inv -> viewModel.reSendBill(inv, state.db.business.defaultBillFormat) }
                            )
                            1 -> ClientsScreen(
                                db = state.db,
                                onAddClient = { n, p, a -> viewModel.addClientFolder(n, p, a) },
                                onEditClient = { c, n, p, a -> viewModel.editClientFolder(c, n, p, a) },
                                onDeleteClient = { c -> viewModel.deleteClientFolder(c) },
                                onStartBillForClient = { c -> billingClient = c; editingInvoice = null; currentTab = 2 },
                                onEditBill = { inv -> editingInvoice = inv; currentTab = 2 },
                                onDeleteBill = { inv -> viewModel.deleteBill(inv) },
                                onReSendBill = { inv, fmt -> viewModel.reSendBill(inv, fmt) },
                                onMarkBillPaid = { inv -> viewModel.markBillPaid(inv) },
                                onSendDueReminder = { c -> viewModel.sendDueReminderForClient(c) },
                                onSendAllDueReminders = { viewModel.sendAllDueRemindersQueue() }
                            )
                            2 -> BillingScreen(
                                db = state.db,
                                preselectedCustomer = billingClient,
                                editingInvoice = editingInvoice,
                                onCancelEdit = { editingInvoice = null; currentTab = 0 },
                                onCreateAndSendBill = { isWalkIn, cust, wName, wPhone, items, gst, branded, fmt, mode, editing ->
                                    viewModel.createAndSendBill(isWalkIn, cust, wName, wPhone, items, gst, branded, fmt, mode, editing)
                                    editingInvoice = null
                                }
                            )
                            3 -> StockScreen(
                                db = state.db,
                                onAddProduct = { viewModel.addProduct(it) },
                                onOneClickSell = { p ->
                                    val line = InvoiceLineItem(p.id, p.name, p.description, p.unit, 1, p.purchasePrice, p.sellingPrice, p.gstRate)
                                    viewModel.createAndSendBill(true, null, "Walk-In Customer", "", listOf(line), state.db.business.gstEnabledByDefault, state.db.business.brandedBillDefault, state.db.business.defaultBillFormat, "UPI")
                                }
                            )
                            4 -> SettingsScreen(
                                business = state.db.business,
                                subscription = state.subscription,
                                supportConfig = state.supportConfig,
                                otaInfo = state.otaInfo,
                                onSaveBusiness = { viewModel.saveBusinessProfile(it) },
                                onPickShopLogo = { logoPicker.launch("image/*") },
                                onPickSignature = { signPicker.launch("image/*") },
                                onApplyReferral = { viewModel.applyReferralCode(it) },
                                onCheckOta = { viewModel.checkOta() },
                                onInstallOta = { viewModel.installOta(it) },
                                onCleanDriveData = { viewModel.cleanLocalAndDriveCache() },
                                onSignOut = { viewModel.signOut() },
                                onRestoreFromDrive = { viewModel.restoreAllFromDrive() },
                                onOpenTools = { showTools = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
