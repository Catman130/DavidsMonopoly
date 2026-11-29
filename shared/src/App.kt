package com.example.davidsmonopoly

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.multiplayer.OnlineSessionState
import com.example.davidsmonopoly.storage.rememberGameSaveStorage
import com.example.davidsmonopoly.ui.screens.GameScreen
import com.example.davidsmonopoly.ui.screens.OnlineLobbyScreen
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
    var lobbyJoinMode by remember { mutableStateOf(false) }

    NebulaMonopolyTheme {
        val uiState by viewModel.uiState.collectAsState()

        when {
            uiState.isGameStarted -> {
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
                    onReconnectOnline = { viewModel.reconnectOnlineSession() },
                    onLeaveOnlineMatch = { viewModel.leaveOnlineSession() },
                )
            }

            uiState.isOnlineLobbyOpen -> {
                val session = uiState.onlineSession
                    ?: OnlineSessionState(serverUrl = getPlatform().defaultServerUrl)
                OnlineLobbyScreen(
                    session = session,
                    initialJoinMode = lobbyJoinMode,
                    onCreateLobby = { url, name -> viewModel.createOnlineLobby(url, name) },
                    onJoinLobby = { url, code, name -> viewModel.joinOnlineLobby(url, code, name) },
                    onReconnect = { viewModel.reconnectOnlineSession() },
                    onUpdateProfile = { name, pawn -> viewModel.updateOnlineProfile(name, pawn) },
                    onSetReady = { ready -> viewModel.setOnlineReady(ready) },
                    onAddAiBot = { name, pawn, personality -> viewModel.addOnlineAiBot(name, pawn, personality) },
                    onUpdateAiBot = { id, name, pawn, personality -> viewModel.updateOnlineAiBot(id, name, pawn, personality) },
                    onRemoveAiBot = { id -> viewModel.removeOnlineAiBot(id) },
                    onStartMatch = { viewModel.startOnlineMatch() },
                    onLeaveLobby = { viewModel.closeOnlineLobby() },
                    onClearError = { viewModel.clearOnlineError() },
                )
            }

            else -> {
                SetupScreen(
                    saveSlots = uiState.saveSlots,
                    onStartGame = { configs -> viewModel.startNewGame(configs) },
                    onLoadSlot = { slotId -> viewModel.loadFromSlot(slotId) },
                    onDeleteSlot = { slotId -> viewModel.deleteSaveSlot(slotId) },
                    onCreateOnlineLobby = {
                        lobbyJoinMode = false
                        viewModel.openOnlineLobby()
                    },
                    onJoinOnlineLobby = {
                        lobbyJoinMode = true
                        viewModel.openOnlineLobby()
                    },
                )
            }
        }
    }
}
