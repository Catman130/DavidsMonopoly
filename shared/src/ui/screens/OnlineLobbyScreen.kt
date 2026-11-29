package com.example.davidsmonopoly.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.multiplayer.ConnectionStatus
import com.example.davidsmonopoly.multiplayer.LobbyAiBot
import com.example.davidsmonopoly.multiplayer.LobbyCodeGenerator
import com.example.davidsmonopoly.multiplayer.LobbyState
import com.example.davidsmonopoly.multiplayer.OnlineSessionState
import com.example.davidsmonopoly.ui.components.PawnToken
import com.example.davidsmonopoly.ui.theme.NebulaColors

private val DEFAULT_AI_BOT_NAMES = listOf("Nova-AI", "Vega-AI", "Orion-AI", "Lyra-AI")

@Composable
fun OnlineLobbyScreen(
    session: OnlineSessionState,
    initialJoinMode: Boolean = false,
    onCreateLobby: (serverUrl: String, displayName: String) -> Unit,
    onJoinLobby: (serverUrl: String, roomCode: String, displayName: String) -> Unit,
    onReconnect: () -> Unit,
    onUpdateProfile: (displayName: String, pawn: PawnType) -> Unit,
    onSetReady: (Boolean) -> Unit,
    onAddAiBot: (name: String, pawn: PawnType, personality: AiPersonality) -> Unit,
    onUpdateAiBot: (botId: String, name: String, pawn: PawnType, personality: AiPersonality) -> Unit,
    onRemoveAiBot: (botId: String) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveLobby: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1228), NebulaColors.DeepSpace, Color(0xFF060A14)),
                ),
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val lobby = session.lobby
        if (lobby == null) {
            OnlineConnectView(
                session = session,
                initialJoinMode = initialJoinMode,
                onCreateLobby = onCreateLobby,
                onJoinLobby = onJoinLobby,
                onBack = onLeaveLobby,
                onClearError = onClearError,
            )
        } else {
            OnlineWaitingRoomView(
                session = session,
                lobby = lobby,
                onReconnect = onReconnect,
                onUpdateProfile = onUpdateProfile,
                onSetReady = onSetReady,
                onAddAiBot = onAddAiBot,
                onUpdateAiBot = onUpdateAiBot,
                onRemoveAiBot = onRemoveAiBot,
                onStartMatch = onStartMatch,
                onLeaveLobby = onLeaveLobby,
                onClearError = onClearError,
            )
        }
    }
}

@Composable
private fun OnlineConnectView(
    session: OnlineSessionState,
    initialJoinMode: Boolean,
    onCreateLobby: (serverUrl: String, displayName: String) -> Unit,
    onJoinLobby: (serverUrl: String, roomCode: String, displayName: String) -> Unit,
    onBack: () -> Unit,
    onClearError: () -> Unit,
) {
    var isJoinMode by remember(initialJoinMode) { mutableStateOf(initialJoinMode) }
    var displayName by remember { mutableStateOf("Commander") }
    var roomCode by remember { mutableStateOf("") }
    val cloudBackendLabel = session.serverUrl.ifBlank { "Firebase Cloud Firestore" }

    val isConnecting = session.connectionStatus == ConnectionStatus.CONNECTING ||
        session.connectionStatus == ConnectionStatus.RECONNECTING
    val normalizedCode = LobbyCodeGenerator.normalize(roomCode)

    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ONLINE MULTIPLAYER",
                    color = NebulaColors.CyanGlow,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                Text(
                    text = "Create a private code lobby or join a friend from anywhere",
                    color = NebulaColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("Back", color = NebulaColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !isJoinMode,
                    onClick = {
                        isJoinMode = false
                        onClearError()
                    },
                    label = {
                        Text(
                            "Create Lobby",
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NebulaColors.CyanGlow.copy(alpha = 0.22f),
                        selectedLabelColor = NebulaColors.CyanGlow,
                    ),
                )
                FilterChip(
                    selected = isJoinMode,
                    onClick = {
                        isJoinMode = true
                        onClearError()
                    },
                    label = {
                        Text(
                            "Join by Code",
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NebulaColors.AnomalyViolet.copy(alpha = 0.24f),
                        selectedLabelColor = NebulaColors.AnomalyViolet,
                    ),
                )
            }

            // Form Card
            Surface(
                color = NebulaColors.SpaceSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NebulaColors.TileBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(20) },
                        label = { Text("Pilot Callsign") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = lobbyTextFieldColors(),
                    )

                    if (isJoinMode) {
                        OutlinedTextField(
                            value = roomCode,
                            onValueChange = { raw ->
                                roomCode = raw.uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(7)
                                onClearError()
                            },
                            label = { Text("6-Character Lobby Code (e.g. K7M-9P2)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = lobbyTextFieldColors(),
                        )
                    } else {
                        Text(
                            text = "You will become the lobby host and receive a shareable 6-character code. Only the host can add AI bots and launch the mission.",
                            color = NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }

                    // Cloud status badge
                    Surface(
                        color = NebulaColors.SafeEmerald.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NebulaColors.SafeEmerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "CLOUD RELAY",
                                color = NebulaColors.SafeEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = cloudBackendLabel,
                                color = NebulaColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (session.errorMessage != null) {
                ErrorBanner(message = session.errorMessage, onDismiss = onClearError)
            }
        }

        Button(
            onClick = {
                if (isJoinMode) {
                    onJoinLobby(cloudBackendLabel, roomCode, displayName)
                } else {
                    onCreateLobby(cloudBackendLabel, displayName)
                }
            },
            enabled = !isConnecting && (!isJoinMode || normalizedCode.length == LobbyCodeGenerator.CODE_LENGTH),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isJoinMode) NebulaColors.AnomalyViolet else NebulaColors.CyanGlow,
                contentColor = if (isJoinMode) Color.White else Color(0xFF041422),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(
                text = when {
                    isConnecting -> "CONNECTING..."
                    isJoinMode -> "JOIN LOBBY"
                    else -> "CREATE LOBBY"
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
        }
    }
}

@Composable
private fun OnlineWaitingRoomView(
    session: OnlineSessionState,
    lobby: LobbyState,
    onReconnect: () -> Unit,
    onUpdateProfile: (displayName: String, pawn: PawnType) -> Unit,
    onSetReady: (Boolean) -> Unit,
    onAddAiBot: (name: String, pawn: PawnType, personality: AiPersonality) -> Unit,
    onUpdateAiBot: (botId: String, name: String, pawn: PawnType, personality: AiPersonality) -> Unit,
    onRemoveAiBot: (botId: String) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveLobby: () -> Unit,
    onClearError: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }
    val localMember = session.localMember
    var nameDraft by remember(localMember?.clientId) { mutableStateOf(localMember?.displayName ?: "") }

    LaunchedEffect(localMember?.displayName) {
        if (localMember != null && nameDraft.isEmpty()) {
            nameDraft = localMember.displayName
        }
    }

    val displayCode = LobbyCodeGenerator.formatDisplay(lobby.code)

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top Code Banner Card
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, NebulaColors.CyanGlow.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "LOBBY CODE • SHARE WITH FRIENDS",
                            color = NebulaColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = displayCode,
                            color = NebulaColors.CyanGlow,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(displayCode))
                                copiedFeedback = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NebulaColors.CyanGlow.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (copiedFeedback) "Copied!" else "Copy Code",
                                color = NebulaColors.CyanGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${lobby.totalSeats}/${lobby.maxPlayers} Pilots (${lobby.members.size} Human • ${lobby.aiBots.size} AI)",
                        color = NebulaColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    ConnectionPill(
                        status = session.connectionStatus,
                        onReconnect = onReconnect,
                    )
                }
            }
        }

        if (session.errorMessage != null) {
            ErrorBanner(message = session.errorMessage, onDismiss = onClearError)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Human Pilots Roster
            Surface(
                color = NebulaColors.SpaceSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NebulaColors.TileBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "HUMAN PILOTS (${lobby.members.size})",
                        color = NebulaColors.CyanGlow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                    )

                    lobby.members.forEach { member ->
                        val isHostMember = member.clientId == lobby.hostClientId
                        val isMe = member.clientId == session.clientId
                        Surface(
                            color = NebulaColors.SpaceSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isMe) 1.5.dp else 1.dp,
                                color = if (isMe) member.pawn.color else NebulaColors.TileBorder,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PawnToken(pawn = member.pawn, size = 34.dp, highlighted = isMe)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = member.displayName,
                                            color = NebulaColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isHostMember) {
                                            BadgeChip("HOST", NebulaColors.GoldUpgrade)
                                        }
                                        if (isMe) {
                                            BadgeChip("YOU", NebulaColors.CyanGlow)
                                        }
                                    }
                                    Text(
                                        text = member.pawn.displayName,
                                        color = NebulaColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                                val statusColor = when {
                                    !member.isConnected -> NebulaColors.AlertRose
                                    member.isReady -> NebulaColors.SafeEmerald
                                    else -> NebulaColors.TextMuted
                                }
                                Text(
                                    text = when {
                                        !member.isConnected -> "OFFLINE"
                                        member.isReady -> "READY"
                                        else -> "WAITING"
                                    },
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            // Local Pilot Customization + Ready Toggle
            if (localMember != null) {
                val otherUsedPawns = (
                    lobby.members.filter { it.clientId != localMember.clientId }.map { it.pawn } +
                        lobby.aiBots.map { it.pawn }
                    ).toSet()

                Surface(
                    color = NebulaColors.SpaceSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, localMember.pawn.color.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "YOUR LOADOUT",
                            color = localMember.pawn.accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it.take(20) },
                                label = { Text("Callsign") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = lobbyTextFieldColors(),
                            )
                            OutlinedButton(
                                onClick = { onUpdateProfile(nameDraft, localMember.pawn) },
                                enabled = nameDraft.trim().isNotEmpty() && nameDraft.trim() != localMember.displayName,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            ) {
                                Text("Save", color = NebulaColors.CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        PawnSelectorRow(
                            selectedPawn = localMember.pawn,
                            disabledPawns = otherUsedPawns,
                            onSelect = { chosen -> onUpdateProfile(nameDraft.ifBlank { localMember.displayName }, chosen) },
                        )

                        Button(
                            onClick = { onSetReady(!localMember.isReady) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (localMember.isReady) NebulaColors.SpaceSurfaceHigh else NebulaColors.SafeEmerald,
                                contentColor = if (localMember.isReady) NebulaColors.SafeEmerald else Color(0xFF032117),
                            ),
                            border = if (localMember.isReady) BorderStroke(1.2.dp, NebulaColors.SafeEmerald) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                        ) {
                            Text(
                                text = if (localMember.isReady) "✓ READY (TAP TO UNREADY)" else "MARK READY",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // AI Opponents Section (Host-only editing!)
            Surface(
                color = NebulaColors.SpaceSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NebulaColors.AnomalyViolet.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI OPPONENTS (${lobby.aiBots.size})",
                                color = NebulaColors.AnomalyViolet,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                            )
                            Text(
                                text = if (session.isHost) {
                                    "Host control — fill open seats with AI pilots"
                                } else {
                                    "Only the lobby host can add or edit AI pilots"
                                },
                                color = NebulaColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        if (session.isHost && lobby.canAddSeat) {
                            OutlinedButton(
                                onClick = {
                                    val nextPawn = PawnType.entries.firstOrNull { it !in lobby.usedPawns } ?: return@OutlinedButton
                                    val nextName = DEFAULT_AI_BOT_NAMES
                                        .firstOrNull { name -> lobby.aiBots.none { it.name == name } }
                                        ?: "Bot-${lobby.aiBots.size + 1}"
                                    onAddAiBot(nextName, nextPawn, AiPersonality.BALANCED)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NebulaColors.AnomalyViolet),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("+ Add AI", color = NebulaColors.AnomalyViolet, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    if (lobby.aiBots.isEmpty()) {
                        Text(
                            text = if (session.isHost) {
                                "No AI pilots added. Play pure human-vs-human or add AI bots above."
                            } else {
                                "No AI pilots in this lobby."
                            },
                            color = NebulaColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    } else {
                        lobby.aiBots.forEach { bot ->
                            AiBotLobbyRow(
                                bot = bot,
                                isHost = session.isHost,
                                otherUsedPawns = (
                                    lobby.members.map { it.pawn } +
                                        lobby.aiBots.filter { it.botId != bot.botId }.map { it.pawn }
                                    ).toSet(),
                                onUpdate = { name, pawn, personality ->
                                    onUpdateAiBot(bot.botId, name, pawn, personality)
                                },
                                onRemove = { onRemoveAiBot(bot.botId) },
                            )
                        }
                    }
                }
            }
        }

        // Bottom Sticky Bar
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (session.isHost && !lobby.canStart) {
                val reason = when {
                    lobby.totalSeats < 2 -> "Add another human pilot or AI bot (minimum 2 pilots)."
                    !lobby.members.all { it.isReady } -> "Waiting for all human pilots to mark Ready."
                    else -> "Waiting for all connected pilots..."
                }
                Text(
                    text = reason,
                    color = NebulaColors.TextSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onLeaveLobby,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(0.8f)
                        .height(48.dp),
                ) {
                    Text("Leave", color = NebulaColors.AlertRose, fontWeight = FontWeight.Bold)
                }

                if (session.isHost) {
                    Button(
                        onClick = onStartMatch,
                        enabled = lobby.canStart && session.connectionStatus == ConnectionStatus.CONNECTED,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NebulaColors.CyanGlow,
                            contentColor = Color(0xFF041422),
                            disabledContainerColor = NebulaColors.SpaceSurfaceHigh,
                            disabledContentColor = NebulaColors.TextMuted,
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                    ) {
                        Text("LAUNCH MISSION", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    }
                } else {
                    Surface(
                        color = NebulaColors.SpaceSurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NebulaColors.TileBorder),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Waiting for Host to Launch...",
                                color = NebulaColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiBotLobbyRow(
    bot: LobbyAiBot,
    isHost: Boolean,
    otherUsedPawns: Set<PawnType>,
    onUpdate: (name: String, pawn: PawnType, personality: AiPersonality) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, bot.personality.accentColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PawnToken(pawn = bot.pawn, size = 32.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = bot.name,
                            color = NebulaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        BadgeChip("AI • ${bot.personality.shortLabel}", bot.personality.accentColor)
                    }
                    Text(
                        text = bot.personality.tagline,
                        color = NebulaColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isHost) {
                    TextButton(
                        onClick = onRemove,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Remove", color = NebulaColors.AlertRose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isHost) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (archetype in AiPersonality.entries) {
                        val selected = bot.personality == archetype
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdate(bot.name, bot.pawn, archetype) },
                            label = { Text(archetype.displayName, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = archetype.accentColor.copy(alpha = 0.24f),
                                selectedLabelColor = archetype.accentColor,
                            ),
                        )
                    }
                }

                PawnSelectorRow(
                    selectedPawn = bot.pawn,
                    disabledPawns = otherUsedPawns,
                    onSelect = { chosen -> onUpdate(bot.name, chosen, bot.personality) },
                )
            }
        }
    }
}

@Composable
private fun PawnSelectorRow(
    selectedPawn: PawnType,
    disabledPawns: Set<PawnType>,
    onSelect: (PawnType) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (pawn in PawnType.entries) {
            val selected = pawn == selectedPawn
            val taken = pawn in disabledPawns
            Surface(
                color = when {
                    selected -> pawn.color.copy(alpha = 0.24f)
                    taken -> NebulaColors.DeepSpace.copy(alpha = 0.45f)
                    else -> NebulaColors.SpaceSurfaceHigh
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = when {
                        selected -> pawn.color
                        taken -> NebulaColors.TileBorder.copy(alpha = 0.3f)
                        else -> NebulaColors.TileBorder
                    },
                ),
                modifier = Modifier.clickable(enabled = !taken && !selected) { onSelect(pawn) },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PawnToken(pawn = pawn, size = 28.dp, highlighted = selected)
                    Text(
                        text = pawn.displayName,
                        color = if (taken) NebulaColors.TextMuted else NebulaColors.TextSecondary,
                        fontSize = 9.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionPill(
    status: ConnectionStatus,
    onReconnect: () -> Unit,
) {
    val (label, color) = when (status) {
        ConnectionStatus.CONNECTED -> "ONLINE" to NebulaColors.SafeEmerald
        ConnectionStatus.CONNECTING -> "CONNECTING..." to NebulaColors.CyanGlow
        ConnectionStatus.RECONNECTING -> "RECONNECTING..." to NebulaColors.GoldUpgrade
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> "RECONNECT" to NebulaColors.AlertRose
    }
    val clickable = status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f)),
        modifier = Modifier.clickable(enabled = clickable, onClick = onReconnect),
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun BadgeChip(label: String, accent: Color) {
    Text(
        text = label,
        color = accent,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        color = NebulaColors.AlertRose.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = message,
                color = NebulaColors.AlertRose,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                Text("OK", color = NebulaColors.AlertRose, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun lobbyTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NebulaColors.CyanGlow,
    unfocusedBorderColor = NebulaColors.TileBorder,
    focusedLabelColor = NebulaColors.CyanGlow,
    focusedTextColor = NebulaColors.TextPrimary,
    unfocusedTextColor = NebulaColors.TextPrimary,
)
