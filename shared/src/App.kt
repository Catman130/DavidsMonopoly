package com.example.davidsmonopoly

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.storage.rememberGameSaveStorage
import com.example.davidsmonopoly.ui.screens.GameScreen
import com.example.davidsmonopoly.ui.screens.SetupScreen
import com.example.davidsmonopoly.ui.theme.NebulaMonopolyTheme
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
    val saveStorage = rememberGameSaveStorage()
    val viewModel: MonopolyViewModel = viewModel {
        MonopolyViewModel(saveStorage = saveStorage)
    }

    NebulaMonopolyTheme {
        val uiState by viewModel.uiState.collectAsState()

        if (!uiState.isGameStarted) {
            SetupScreen(
                saveSlots = uiState.saveSlots,
                onStartGame = { configs -> viewModel.startNewGame(configs) },
                onLoadSlot = { slotId -> viewModel.loadFromSlot(slotId) },
                onDeleteSlot = { slotId -> viewModel.deleteSaveSlot(slotId) },
            )
        } else {
            GameScreen(
                state = uiState,
                onRollDice = { viewModel.onRollDiceClicked() },
                onPayBail = { viewModel.onPayStasisBail() },
                onUsePass = { viewModel.onUseStasisPass() },
                onBuyProperty = { viewModel.onBuyOfferedProperty() },
                onDeclineProperty = { viewModel.onDeclineOfferedProperty() },
                onConfirmEventCard = { viewModel.onConfirmEventCard() },
                onUpgradeProperty = { tileIdx -> viewModel.onUpgradeProperty(tileIdx) },
                onDowngradeProperty = { tileIdx -> viewModel.onDowngradeProperty(tileIdx) },
                onEndTurn = { viewModel.onEndTurnClicked() },
                onInspectTile = { tileIdx -> viewModel.inspectTile(tileIdx) },
                onCenterPlayer = { viewModel.requestCenterOnCurrentPlayer() },
                onDismissTurnSummary = { viewModel.dismissTurnSummary() },
                onQuickSave = { viewModel.quickSaveActiveSlot() },
                onSaveSlot = { slotId -> viewModel.saveToSlot(slotId) },
                onLoadSlot = { slotId -> viewModel.loadFromSlot(slotId) },
                onDeleteSlot = { slotId -> viewModel.deleteSaveSlot(slotId) },
                onSaveAndExit = { viewModel.saveAndReturnToSetup() },
                onReturnToSetup = { viewModel.returnToSetup() },
                isDesktopPlatform = getPlatform().isDesktop,
                onToggleForceBuyableRoll = { viewModel.toggleForceNextRollToBuyableProperty() },
                onOpenBlackjack = { viewModel.onOpenBlackjack() },
                onStartBlackjackHand = { bet -> viewModel.onStartBlackjackHand(bet) },
                onBlackjackHit = { viewModel.onBlackjackHit() },
                onBlackjackStand = { viewModel.onBlackjackStand() },
                onBlackjackDoubleDown = { viewModel.onBlackjackDoubleDown() },
                onBlackjackSplit = { viewModel.onBlackjackSplit() },
                onCloseBlackjack = { viewModel.onCloseBlackjack() },
            )
        }
    }
}
