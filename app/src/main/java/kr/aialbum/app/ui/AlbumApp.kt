package kr.aialbum.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.ui.components.StepBar
import kr.aialbum.app.ui.screens.EditorScreen
import kr.aialbum.app.ui.screens.OrderScreen
import kr.aialbum.app.ui.screens.ProofScreen
import kr.aialbum.app.ui.screens.ScanScreen
import kr.aialbum.app.ui.screens.SpecScreen
import kr.aialbum.app.ui.screens.YearScreen
import kr.aialbum.app.ui.theme.Paper

@Composable
fun AlbumApp(vm: AlbumViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.toast) {
        val message = state.toast ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        vm.consumeToast()
    }
    BackHandler(enabled = state.step != WizardStep.YEAR || state.receipt != null) {
        vm.back()
    }
    Scaffold(
        containerColor = Paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { _ ->
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
        ) {
            if (state.receipt == null) {
                StepBar(state.step)
            }
            AnimatedContent(
                targetState = state.step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState.index >= initialState.index
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally { it / 5 * dir } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it / 5 * dir } + fadeOut())
                },
                label = "wizard",
            ) { step ->
                when (step) {
                    WizardStep.YEAR -> YearScreen(state, vm)
                    WizardStep.SCAN -> ScanScreen(state, vm, onNext = vm::openSpec)
                    WizardStep.SPEC -> SpecScreen(state, vm, onNext = vm::confirmSpec)
                    WizardStep.EDITOR -> EditorScreen(state, vm, onNext = vm::openProof)
                    WizardStep.PROOF -> ProofScreen(state, vm, onOrder = vm::openOrder)
                    WizardStep.ORDER -> OrderScreen(state, vm)
                }
            }
        }
    }
}
