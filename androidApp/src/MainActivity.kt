package com.example.davidsmonopoly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.ui.screens.GameScreen
import com.example.davidsmonopoly.ui.theme.NebulaMonopolyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            App()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}

@Preview
@Composable
fun GameBoardAndroidPreview() {
    val engine = MonopolyGameEngine()
    val baseState = engine.createNewGame(
        listOf(
            PlayerSetupConfig("Commander", PawnType.STARFIGHTER, isAi = false),
            PlayerSetupConfig("Nova-AI", PawnType.HOVER_DRONE, isAi = true),
        ),
    )
    val previewState = baseState.copy(
        players = baseState.players.mapIndexed { idx, p ->
            if (idx == 0) p.copy(position = 5, cash = 1320) else p.copy(position = 12, cash = 1410)
        },
        ownerships = mapOf(
            1 to PropertyOwnership(1, ownerId = 0, upgradeLevel = 3),
            3 to PropertyOwnership(3, ownerId = 0, upgradeLevel = 5),
            6 to PropertyOwnership(6, ownerId = 1, upgradeLevel = 2),
        ),
    )
    NebulaMonopolyTheme {
        GameScreen(
            state = previewState,
            onRollDice = {},
            onPayBail = {},
            onUsePass = {},
            onBuyProperty = {},
            onDeclineProperty = {},
            onConfirmEventCard = {},
            onUpgradeProperty = {},
            onDowngradeProperty = {},
            onEndTurn = {},
            onInspectTile = {},
            onCenterPlayer = {},
            onReturnToSetup = {},
        )
    }
}
