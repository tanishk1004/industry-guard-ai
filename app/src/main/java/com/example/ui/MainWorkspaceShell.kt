package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Vrpano
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.UiState
import com.example.ui.screens.AgentCommandCenterScreen
import com.example.ui.screens.ArInspectionScreen
import com.example.ui.screens.CommandCenterScreen
import com.example.ui.screens.CopilotScreen
import com.example.ui.screens.DatasetManagementScreen
import com.example.ui.screens.DigitalTwin3DScreen
import com.example.ui.screens.FactoryMonitorScreen
import com.example.ui.screens.FailureSimulationScreen
import com.example.ui.screens.IncidentInvestigationScreen
import com.example.ui.screens.MachineManagementScreen
import com.example.ui.screens.MaintenanceManagementScreen
import com.example.ui.screens.MaintenanceTrainingScreen
import com.example.ui.screens.MultimodalLabScreen
import com.example.ui.screens.PredictiveMaintenanceScreen
import com.example.ui.screens.ReportsAnalyticsScreen
import com.example.ui.screens.SettingsSecurityScreen
import com.example.ui.screens.VrFactoryScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainWorkspaceShell(
    viewModel: IndustrialViewModel,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: WorkspaceRoute.COMMAND_CENTER.route
    val currentWorkspace = WorkspaceRoute.entries.firstOrNull { it.route == currentRoute }
        ?: WorkspaceRoute.COMMAND_CENTER

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val banner by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val selectedMachine by viewModel.selectedMachineCode.collectAsStateWithLifecycle()

    LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun navigateTo(dest: WorkspaceRoute) {
        navController.navigate(dest.route) {
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawerState.close() }
    }

    val drawerContent: @Composable () -> Unit = {
        SidebarContent(
            currentRoute = currentRoute,
            factoryName = profile?.selectedFactory ?: "Plant A — Smart Assembly",
            operatorName = profile?.displayName ?: "Reliability Engineer",
            operatorRole = profile?.role ?: "Lead Reliability Engineer",
            onSelectRoute = { navigateTo(it) }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(IndustrialNavy)) {
        val isExpandedTablet = maxWidth >= 840.dp

        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = IndustrialGraphite,
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .border(1.dp, IndustrialBorder)
                ) {
                    drawerContent()
                }
                WorkspaceScaffold(
                    currentWorkspace = currentWorkspace,
                    selectedMachine = selectedMachine,
                    showDrawerButton = false,
                    onOpenDrawer = {},
                    snackbarHostState = snackbarHostState,
                    showBottomBar = false,
                    currentRoute = currentRoute,
                    onNavigate = { navigateTo(it) }
                ) { innerModifier ->
                    WorkspaceNavHost(navController, viewModel, onSignOut, ::navigateTo, innerModifier)
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = IndustrialGraphite,
                        drawerContentColor = TextPrimary,
                        modifier = Modifier.width(292.dp)
                    ) {
                        drawerContent()
                    }
                }
            ) {
                WorkspaceScaffold(
                    currentWorkspace = currentWorkspace,
                    selectedMachine = selectedMachine,
                    showDrawerButton = true,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    snackbarHostState = snackbarHostState,
                    showBottomBar = true,
                    currentRoute = currentRoute,
                    onNavigate = { navigateTo(it) }
                ) { innerModifier ->
                    WorkspaceNavHost(navController, viewModel, onSignOut, ::navigateTo, innerModifier)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspaceScaffold(
    currentWorkspace: WorkspaceRoute,
    selectedMachine: String,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    snackbarHostState: SnackbarHostState,
    showBottomBar: Boolean,
    currentRoute: String,
    onNavigate: (WorkspaceRoute) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val quickTabs = listOf(
        WorkspaceRoute.COMMAND_CENTER,
        WorkspaceRoute.AI_FAILURE_XRAY,
        WorkspaceRoute.MULTIMODAL_LAB,
        WorkspaceRoute.AGENT_CENTER,
        WorkspaceRoute.COPILOT
    )

    Scaffold(
        containerColor = IndustrialNavy,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = IndustrialGraphite,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    if (showDrawerButton) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("open_drawer_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Open workspace menu", tint = ElectricCyan)
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = currentWorkspace.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentWorkspace.category} • Active: $selectedMachine • SIMULATED",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Surface(
                        color = StatusAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .border(1.dp, StatusAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(StatusGreen, CircleShape)
                            )
                            Text("SIM LIVE", style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = IndustrialGraphite,
                    contentColor = TextPrimary,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    quickTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onNavigate(tab) },
                            icon = {
                                Icon(
                                    imageVector = iconForWorkspace(tab),
                                    contentDescription = tab.title
                                )
                            },
                            label = {
                                Text(
                                    text = tab.shortLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ElectricCyan,
                                selectedTextColor = ElectricCyan,
                                indicatorColor = ElectricCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("bottom_nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        content(Modifier.fillMaxSize().padding(paddingValues))
    }
}

@Composable
private fun SidebarContent(
    currentRoute: String,
    factoryName: String,
    operatorName: String,
    operatorRole: String,
    onSelectRoute: (WorkspaceRoute) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Surface(
                color = ElectricCyan.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = ElectricCyan)
                }
            }
            Column {
                Text("INDUSTRIAL-GUARD X", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                Text(factoryName, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Surface(
            color = IndustrialCard,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .border(1.dp, IndustrialBorder, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(operatorName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(operatorRole, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            }
        }

        Spacer(Modifier.height(6.dp))
        val grouped = WorkspaceRoute.entries.groupBy { it.category }
        grouped.forEach { (category, routes) ->
            Text(
                text = category.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp)
            )
            routes.forEach { item ->
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item) },
                    icon = {
                        Icon(
                            imageVector = iconForWorkspace(item),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.16f),
                        selectedIconColor = ElectricCyan,
                        selectedTextColor = ElectricCyan,
                        unselectedContainerColor = IndustrialGraphite,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .testTag("drawer_nav_${item.route}")
                )
            }
            HorizontalDivider(color = IndustrialBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}

@Composable
private fun WorkspaceNavHost(
    navController: androidx.navigation.NavHostController,
    viewModel: IndustrialViewModel,
    onSignOut: () -> Unit,
    onNavigate: (WorkspaceRoute) -> Unit,
    modifier: Modifier
) {
    NavHost(
        navController = navController,
        startDestination = WorkspaceRoute.COMMAND_CENTER.route,
        modifier = modifier
    ) {
        composable(WorkspaceRoute.COMMAND_CENTER.route) {
            CommandCenterScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.FACTORY_MONITOR.route) {
            FactoryMonitorScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.MACHINE_MANAGEMENT.route) {
            MachineManagementScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.MULTIMODAL_LAB.route) {
            MultimodalLabScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.AGENT_CENTER.route) {
            AgentCommandCenterScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.INCIDENTS.route) {
            IncidentInvestigationScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.PREDICTIVE.route) {
            PredictiveMaintenanceScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.DIGITAL_TWIN_3D.route) {
            DigitalTwin3DScreen(viewModel = viewModel, xRayPrimaryMode = false, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.AI_FAILURE_XRAY.route) {
            DigitalTwin3DScreen(viewModel = viewModel, xRayPrimaryMode = true, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.AR_INSPECTION.route) {
            ArInspectionScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.VR_FACTORY.route) {
            VrFactoryScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.SIMULATION_LAB.route) {
            FailureSimulationScreen(viewModel = viewModel, onNavigate = onNavigate)
        }
        composable(WorkspaceRoute.MAINTENANCE_TRAINING.route) {
            MaintenanceTrainingScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.MAINTENANCE_MGMT.route) {
            MaintenanceManagementScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.DATASETS.route) {
            DatasetManagementScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.REPORTS.route) {
            ReportsAnalyticsScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.COPILOT.route) {
            CopilotScreen(viewModel = viewModel)
        }
        composable(WorkspaceRoute.SETTINGS.route) {
            SettingsSecurityScreen(viewModel = viewModel, onSignOut = onSignOut)
        }
    }
}

private fun iconForWorkspace(route: WorkspaceRoute): ImageVector = when (route) {
    WorkspaceRoute.COMMAND_CENTER -> Icons.Default.Dashboard
    WorkspaceRoute.FACTORY_MONITOR -> Icons.Default.Factory
    WorkspaceRoute.MACHINE_MANAGEMENT -> Icons.Default.PrecisionManufacturing
    WorkspaceRoute.MULTIMODAL_LAB -> Icons.Default.Science
    WorkspaceRoute.AGENT_CENTER -> Icons.Default.AccountTree
    WorkspaceRoute.INCIDENTS -> Icons.Default.ReportProblem
    WorkspaceRoute.PREDICTIVE -> Icons.Default.Timeline
    WorkspaceRoute.DIGITAL_TWIN_3D -> Icons.Default.ViewInAr
    WorkspaceRoute.AI_FAILURE_XRAY -> Icons.Default.Visibility
    WorkspaceRoute.AR_INSPECTION -> Icons.Default.ViewInAr
    WorkspaceRoute.VR_FACTORY -> Icons.Default.Vrpano
    WorkspaceRoute.SIMULATION_LAB -> Icons.Default.Tune
    WorkspaceRoute.MAINTENANCE_TRAINING -> Icons.Default.School
    WorkspaceRoute.MAINTENANCE_MGMT -> Icons.Default.Build
    WorkspaceRoute.DATASETS -> Icons.Default.Dataset
    WorkspaceRoute.REPORTS -> Icons.Default.Analytics
    WorkspaceRoute.COPILOT -> Icons.Default.Chat
    WorkspaceRoute.SETTINGS -> Icons.Default.Settings
}
