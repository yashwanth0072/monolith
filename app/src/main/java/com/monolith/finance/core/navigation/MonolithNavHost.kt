package com.monolith.finance.core.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.monolith.finance.core.designsystem.MonolithColors
import com.monolith.finance.feature.accounts.AccountDetailScreen
import com.monolith.finance.feature.accounts.AccountsScreen
import com.monolith.finance.feature.attachments.AttachmentsScreen
import com.monolith.finance.feature.backup.BackupScreen
import com.monolith.finance.feature.goals.GoalDetailScreen
import com.monolith.finance.feature.goals.GoalsScreen
import com.monolith.finance.feature.home.HomeScreen
import com.monolith.finance.feature.imports.ImportScreen
import com.monolith.finance.feature.instruments.InstrumentsScreen
import com.monolith.finance.feature.loans.LoanDetailScreen
import com.monolith.finance.feature.loans.LoansScreen
import com.monolith.finance.feature.more.MoreScreen
import com.monolith.finance.feature.reports.MonthlyReportScreen
import com.monolith.finance.feature.reports.ReportsScreen
import com.monolith.finance.feature.settings.SettingsScreen
import com.monolith.finance.feature.subscriptions.SubscriptionDetailScreen
import com.monolith.finance.feature.subscriptions.SubscriptionsScreen
import com.monolith.finance.feature.transactions.AddTransactionScreen
import com.monolith.finance.feature.transactions.TransactionDetailScreen
import com.monolith.finance.feature.transactions.TransactionHistoryScreen

@Composable
fun MonolithNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute?.startsWith("add") != true
    val selectedTab: String? = when {
        currentRoute == null -> null
        currentRoute == Routes.HOME || currentRoute == Routes.TRANSACTIONS || currentRoute.startsWith("transaction/") -> Routes.HOME
        currentRoute == Routes.GOALS || currentRoute.startsWith("goal/") -> Routes.GOALS
        currentRoute == Routes.REPORTS || currentRoute.startsWith("report/") -> Routes.REPORTS
        else -> Routes.MORE
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().background(MonolithColors.Background),
        containerColor = MonolithColors.Background,
        bottomBar = {
            if (showBottomBar) {
                MonolithBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { route ->
                        navController.navigate(route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onAdd = { navController.navigate(Routes.ADD) },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(240)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                    onOpenGoals = { navController.navigate(Routes.GOALS) { launchSingleTop = true } },
                    onOpenTransactions = { navController.navigate(Routes.TRANSACTIONS) },
                    onOpenAddTransaction = { navController.navigate(Routes.ADD) },
                    onOpenGoal = { navController.navigate(Routes.goalDetail(it)) },
                    onOpenTransaction = { navController.navigate(Routes.transactionDetail(it)) },
                    onOpenSubscriptions = { navController.navigate(Routes.SUBSCRIPTIONS) },
                )
            }
            composable(Routes.GOALS) {
                GoalsScreen(onOpenGoal = { navController.navigate(Routes.goalDetail(it)) })
            }
            composable(Routes.REPORTS) {
                ReportsScreen(
                    onOpenMonthlyReport = { year, month -> navController.navigate(Routes.reportDetail(year, month)) },
                    onOpenAddTransaction = { navController.navigate(Routes.ADD) },
                )
            }
            composable(Routes.MORE) {
                MoreScreen(
                    onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                    onOpenInstruments = { navController.navigate(Routes.INSTRUMENTS) },
                    onOpenSubscriptions = { navController.navigate(Routes.SUBSCRIPTIONS) },
                    onOpenLoans = { navController.navigate(Routes.LOANS) },
                    onOpenImports = { navController.navigate(Routes.IMPORTS) },
                    onOpenAttachments = { navController.navigate(Routes.ATTACHMENTS) },
                    onOpenBackup = { navController.navigate(Routes.BACKUP) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }
            composable(
                route = Routes.ADD_PATTERN,
                arguments = listOf(navArgument("editId") { type = NavType.LongType; defaultValue = -1L }),
            ) {
                AddTransactionScreen(
                    onClose = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                )
            }
            composable(Routes.TRANSACTIONS) {
                TransactionHistoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenEntry = { navController.navigate(Routes.transactionDetail(it)) },
                    onAddTransaction = { navController.navigate(Routes.ADD) },
                )
            }
            composable(
                route = Routes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("entryId") { type = NavType.LongType }),
            ) {
                TransactionDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenEntry = { navController.navigate(Routes.transactionDetail(it)) },
                    onEditEntry = { navController.navigate(Routes.add(it)) },
                )
            }
            composable(
                route = Routes.GOAL_DETAIL,
                arguments = listOf(navArgument("goalId") { type = NavType.LongType }),
            ) {
                GoalDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ACCOUNTS) {
                AccountsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAccount = { navController.navigate(Routes.accountDetail(it)) },
                    onOpenInstruments = { navController.navigate(Routes.INSTRUMENTS) },
                )
            }
            composable(
                route = Routes.ACCOUNT_DETAIL,
                arguments = listOf(navArgument("accountId") { type = NavType.LongType }),
            ) {
                AccountDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenEntry = { navController.navigate(Routes.transactionDetail(it)) },
                )
            }
            composable(Routes.INSTRUMENTS) {
                InstrumentsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.SUBSCRIPTIONS) {
                SubscriptionsScreen(onOpenSubscription = { navController.navigate(Routes.subscriptionDetail(it)) })
            }
            composable(
                route = Routes.SUBSCRIPTION_DETAIL,
                arguments = listOf(navArgument("subscriptionId") { type = NavType.LongType }),
            ) {
                SubscriptionDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.LOANS) {
                LoansScreen(onOpenLoan = { navController.navigate(Routes.loanDetail(it)) })
            }
            composable(
                route = Routes.LOAN_DETAIL,
                arguments = listOf(navArgument("loanId") { type = NavType.LongType }),
            ) {
                LoanDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.REPORT_DETAIL,
                arguments = listOf(
                    navArgument("year") { type = NavType.IntType },
                    navArgument("month") { type = NavType.IntType },
                ),
            ) {
                MonthlyReportScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateMonth = { year, month -> navController.navigate(Routes.reportDetail(year, month)) },
                    onOpenEntry = { navController.navigate(Routes.transactionDetail(it)) },
                )
            }
            composable(Routes.IMPORTS) {
                ImportScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                )
            }
            composable(Routes.ATTACHMENTS) {
                AttachmentsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenImports = { navController.navigate(Routes.IMPORTS) },
                    onOpenAttachments = { navController.navigate(Routes.ATTACHMENTS) },
                    onOpenInstruments = { navController.navigate(Routes.INSTRUMENTS) },
                    onOpenBackup = { navController.navigate(Routes.BACKUP) },
                )
            }
            composable(Routes.BACKUP) {
                BackupScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
