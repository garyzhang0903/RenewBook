package com.renewbook.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyant.backdrop.backdrops.layerBackdrop
import com.renewbook.app.ui.components.DockTab
import com.renewbook.app.ui.components.isLiquidGlassSupported
import com.renewbook.app.ui.components.FloatingDock
import com.renewbook.app.ui.components.TopAlert
import com.renewbook.app.ui.screens.AboutScreen
import com.renewbook.app.ui.screens.AddEditScreen
import com.renewbook.app.ui.screens.SettingsScreen
import com.renewbook.app.ui.screens.StorageScreen
import com.renewbook.app.ui.screens.DetailScreen
import com.renewbook.app.ui.screens.HomeScreen
import com.renewbook.app.ui.screens.OverdueScreen

/** 删除后可撤销的时长（秒）：15 秒，够从详情页退回来再点 */
private const val UNDO_WINDOW_MS = 15_000L

@Composable
fun RenewBookRoot() {
    val viewModel: BookViewModel = viewModel()
    // 用 Activity 作用域里的同一个 SettingsViewModel，保证设置页改了外观、外层主题立刻跟着变
    val settingsViewModel: SettingsViewModel = viewModel()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    // 过场曲线：快起、匀速推进、最后轻微缓停；每次过场各建一个 tween，
    // 避免 Compose 1.9 里共享 TransitionSpec 实例带来的调用点限制
    // 首页 / 过期页是平级切换，用短促的交叉淡入，不做整幅滑动
    val tabEnter: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> EnterTransition =
        { fadeIn(tween(180)) }
    val tabExit: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.() -> ExitTransition =
        { fadeOut(tween(120)) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    // 底栏要去的页面：底栏点/拖确定目标后立即更新，路由跟上时再清空。
    // 这样快速连续操作也一定落在最后一个目标上，不会出现只挪了滑块没换页。
    val initialRoute = remember { navController.currentDestination?.route }
    var requestedTab by remember {
        mutableStateOf(
            when (initialRoute) {
                "overdue" -> DockTab.Overdue
                "home" -> DockTab.Home
                else -> null
            }
        )
    }
    // 目标只在「路由真的到位」时才清空。
    // 以前用 try/finally 一发出导航就清掉：上一次 navigate 还没落定时再滑一次，
    // 这次目标被清掉、页面也停在原地，正是「滑过去了不回新页」的来源。
    LaunchedEffect(route, requestedTab) {
        val wanted = requestedTab ?: return@LaunchedEffect
        val onTarget = when (wanted) {
            DockTab.Home -> route == "home"
            DockTab.Overdue -> route == "overdue"
        }
        if (onTarget) {
            requestedTab = null
            return@LaunchedEffect
        }
        // 不在首页 / 过期页（详情、设置这类）时先别导航，等回到能跳的页面再说
        if (route != "home" && route != "overdue") return@LaunchedEffect
        when (wanted) {
            // 过期页叠在首页上面，返回真回到首页
            DockTab.Overdue -> navController.navigate("overdue") {
                popUpTo("home") { inclusive = false }
                launchSingleTop = true
            }
            DockTab.Home -> navController.navigate("home") {
                popUpTo("home") { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val showDock = route == "home" || route == "overdue"

    // 通知点进来：直接打开那一条订阅
    val pendingId by DeepLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingId) {
        val target = pendingId
        if (target != null) {
            DeepLink.consume()
            navController.navigate("detail/$target") { launchSingleTop = true }
        }
    }

    // 顶部提醒统一走 Alerts，删完立刻给一次明确反馈，并带「撤销」
    val alert by Alerts.state.collectAsStateWithLifecycle()

    val liquid = isLiquidGlassSupported
    val background = MaterialTheme.colorScheme.background
    // 整页录进背板，底栏浮在它上面采样做模糊 / 折射
    val pageBackdrop = if (liquid) rememberPageBackdrop(background) else null
    // 背板「真的录到内容」的标记。
    // 冷启动第一帧背板还是空的，那时建出来的玻璃只会画成一层看不见的薄膜（浅色下等于消失），
    // 而且之后没有任何东西触发它重画 —— 用户看到的就是「冷启动底栏没有液态玻璃，
    // 从二级页返回一次才恢复」。所以等录制图层布局完成 + 两帧后，再让玻璃节点第一次组合出来。
    var layerLaidOut by remember(pageBackdrop) { mutableStateOf(false) }
    var pageBackdropReady by remember(pageBackdrop) { mutableStateOf(pageBackdrop == null) }
    LaunchedEffect(pageBackdrop, layerLaidOut) {
        if (pageBackdrop == null || !layerLaidOut) return@LaunchedEffect
        // 让被录制的页面先完整画两帧，背板纹理里才有内容
        repeat(2) { withFrameNanos { } }
        pageBackdropReady = true
    }
    // 兜底：万一上面那个信号没来（极端机型 / 布局被跳过），10 帧后也必须放行，不能一直没玻璃
    LaunchedEffect(pageBackdrop) {
        if (pageBackdrop == null) return@LaunchedEffect
        repeat(10) { withFrameNanos { } }
        pageBackdropReady = true
    }
    // 弹层槽位：页面里的弹层投递到这里，由下面渲染在录制图层外面
    val overlay = remember { OverlayHost() }
    // 弹层要知道页面底下有没有菜单栏，好决定抬多高
    overlay.dockVisible = showDock

    CompositionLocalProvider(
        LocalPageBackdrop provides pageBackdrop,
        LocalBackdropReady provides pageBackdropReady,
        LocalOverlayHost provides overlay
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
        ) {
            // 内容层：录进 backdrop 供底栏采样；底栏本身画在它上面，不会被采进去
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop)
                        else Modifier
                    )
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) layerLaidOut = true
                    }
            ) {
            // 这一层里的玻璃不能采样背板（会采到自己），交给 LiquidBackdrop 自动降级
            CompositionLocalProvider(LocalInRecordedLayer provides (pageBackdrop != null)) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.fillMaxSize(),
            // 统一的侧滑过场：新页面从右侧整幅推入，旧页面只退 1/4 幅（视差），返回时镜像。
            enterTransition = {
                slideInHorizontally(tween(340, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { it }
            },
            exitTransition = {
                slideOutHorizontally(tween(340, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { -it / 4 }
            },
            popEnterTransition = {
                slideInHorizontally(tween(340, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { -it / 4 }
            },
            popExitTransition = {
                slideOutHorizontally(tween(340, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))) { it }
            }
        ) {
            composable(
                route = "home",
                enterTransition = tabEnter,
                exitTransition = tabExit,
                popEnterTransition = tabEnter,
                popExitTransition = tabExit
            ) {
                HomeScreen(
                    data = data,
                    onOpen = { navController.navigate("detail/$it") },
                    onOpenOverdue = { navController.navigate("overdue") },
                    onAdd = { navController.navigate("add") },
                    onOpenStorage = { navController.navigate("storage") },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenAbout = { navController.navigate("about") }
                )
            }

            composable(
                route = "overdue",
                enterTransition = tabEnter,
                exitTransition = tabExit,
                popEnterTransition = tabEnter,
                popExitTransition = tabExit
            ) {
                OverdueScreen(
                    data = data,
                    onOpen = { navController.navigate("detail/$it") }
                )
            }

            composable("storage") {
                StorageScreen(onBack = { navController.popBackStack() })
            }

            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = settingsViewModel
                )
            }

            composable("about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }

            composable("add") {
                AddEditScreen(
                    data = data,
                    editingId = null,
                    onBack = { navController.popBackStack() },
                    onSave = { subscription ->
                        viewModel.save(subscription)
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = "edit/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                AddEditScreen(
                    data = data,
                    editingId = id,
                    onBack = { navController.popBackStack() },
                    onSave = { subscription ->
                        viewModel.save(subscription)
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = "detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                DetailScreen(
                    data = data,
                    id = id,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("edit/$id") },
                    onMarkPaid = { viewModel.markPaid(id) },
                    onUndoPaid = {
                        // 和删除一样给一条顶部反馈，文案风格一致
                        Alerts.show("已撤销这次续费标记", durationMillis = 3_000L)
                        viewModel.undoPaid(id)
                    },
                    onRenewAgain = { viewModel.renewAgain(id) },
                    onDelete = {
                        val name = data.find(id)?.name ?: "这一条订阅"
                        viewModel.delete(id)
                        navController.popBackStack("home", inclusive = false)
                        Alerts.show(
                            text = "已删除「$name」，15 秒内可撤销",
                            actionLabel = "撤销",
                            action = {
                                viewModel.undoDelete()
                                Alerts.clear()
                            },
                            durationMillis = UNDO_WINDOW_MS
                        )
                    }
                )
            }
        }
            }

        }

        if (showDock) {
            val visualTab = requestedTab ?: if (route == "overdue") DockTab.Overdue else DockTab.Home
            FloatingDock(
                active = visualTab,
                onHome = { requestedTab = DockTab.Home },
                onOverdue = { requestedTab = DockTab.Overdue },
                onAdd = { navController.navigate("add") },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // 页面底部的主按钮（保存 / 标记已续费）：也画在录制图层外面。
        // 显隐跟着路由走：页面一开始返回（路由已变成 home）就立刻消失，
        // 不再等旧页面 340ms 的退出动画跑完，否则会「很晚才消失」，看着很别扭。
        // 也按路由区分归属：详情 → 编辑时两个页面同时在场，不会互相顶掉按钮。
        val bottomActive = when (overlay.bottomRoute) {
            null -> false
            "add" -> route == "add"
            "edit" -> route?.startsWith("edit/") == true
            "detail" -> route?.startsWith("detail/") == true
            else -> false
        }
        if (bottomActive && overlay.sheet == null) overlay.bottom?.invoke()

        // 弹层画在这里：录制图层外面、底栏上面，所以玻璃能采样到真实页面
        overlay.sheet?.invoke()

        // 顶部提醒用独立槽位，能盖在弹层上面
        overlay.alert?.invoke()

        // 顶部提醒画在弹层、主按钮之上：永远在最上面，且不在录制图层里
        val current = alert
        if (current != null) {
            key(current.id) {
                TopAlert(
                    text = current.text,
                    actionLabel = current.actionLabel,
                    onAction = current.action,
                    onDismiss = { Alerts.clear() },
                    durationMillis = current.durationMillis
                )
            }
        }
    }
    }
}
