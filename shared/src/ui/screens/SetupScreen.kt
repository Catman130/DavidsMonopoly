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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.storage.SAVE_SLOT_COUNT
import com.example.davidsmonopoly.storage.SaveSlotSummary
import com.example.davidsmonopoly.ui.components.PawnToken
import com.example.davidsmonopoly.ui.theme.NebulaColors

private data class EditableSlot(
    val name: String,
    val pawn: PawnType,
    val isAi: Boolean,
    val aiPersonality: AiPersonality = AiPersonality.BALANCED,
)

@Composable
fun SetupScreen(
    saveSlots: Map<Int, SaveSlotSummary> = emptyMap(),
    onStartGame: (List<PlayerSetupConfig>) -> Unit,
    onLoadSlot: (Int) -> Unit = {},
    onDeleteSlot: (Int) -> Unit = {},
    onCreateOnlineLobby: () -> Unit = {},
    onJoinOnlineLobby: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var playerCount by remember { mutableIntStateOf(2) }
    val slots = remember {
        mutableStateListOf(
            EditableSlot(name = "Commander", pawn = PawnType.STARFIGHTER, isAi = false, aiPersonality = AiPersonality.BALANCED),
            EditableSlot(name = "Nova-AI", pawn = PawnType.HOVER_DRONE, isAi = true, aiPersonality = AiPersonality.BALANCED),
            EditableSlot(name = "Vega-AI", pawn = PawnType.QUANTUM_CORE, isAi = true, aiPersonality = AiPersonality.AGGRESSIVE),
            EditableSlot(name = "Orion-AI", pawn = PawnType.MECH_WALKER, isAi = true, aiPersonality = AiPersonality.UPGRADER),
        )
    }

    val activeSlots = slots.take(playerCount)
    val usedPawns = activeSlots.map { it.pawn }.toSet()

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
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NEBULA FRONTIER",
                        color = NebulaColors.CyanGlow,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sci-Fi Property Strategy",
                        color = NebulaColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                // Online Multiplayer Code Lobby Card
                Surface(
                    color = NebulaColors.SpaceSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, NebulaColors.CyanGlow.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "ONLINE MULTIPLAYER • CODE LOBBY",
                            color = NebulaColors.CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.3.sp,
                        )
                        Text(
                            text = "Host a room with a 6-character code, invite friends across devices, add AI bots (host only), and watch Orbital Blackjack live.",
                            color = NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onCreateOnlineLobby,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NebulaColors.CyanGlow,
                                    contentColor = Color(0xFF041422),
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Create Lobby", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            OutlinedButton(
                                onClick = onJoinOnlineLobby,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, NebulaColors.AnomalyViolet),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Join by Code", color = NebulaColors.AnomalyViolet, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // Saved Missions (3 Manual Slots)
                SavedMissionsCard(
                    saveSlots = saveSlots,
                    onLoadSlot = onLoadSlot,
                    onDeleteSlot = onDeleteSlot,
                )

                // Feature highlights pill card
                Surface(
                    color = NebulaColors.SpaceSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NebulaColors.TileBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "MISSION BRIEFING",
                            color = NebulaColors.CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = "• 40 original sci-fi sectors & 6 custom starcraft pawns\n" +
                                "• Railroads & utilities replaced with 6 Safe Areas (no rent)\n" +
                                "• No color sets — upgrade any owned sector individually (Lv.0 → Lv.5)\n" +
                                "• 3 manual local save slots with one-tap quick save",
                            color = NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }

                // Player Count selector
                Surface(
                    color = NebulaColors.SpaceSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NebulaColors.TileBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "PILOTS",
                            color = NebulaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (count in 2..4) {
                                FilterChip(
                                    selected = playerCount == count,
                                    onClick = { playerCount = count },
                                    label = { Text("$count", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NebulaColors.CyanGlow.copy(alpha = 0.22f),
                                        selectedLabelColor = NebulaColors.CyanGlow,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Player configuration cards
                activeSlots.forEachIndexed { idx, slot ->
                    PlayerSlotCard(
                        index = idx,
                        slot = slot,
                        takenByOthers = usedPawns - slot.pawn,
                        onNameChange = { newName -> slots[idx] = slot.copy(name = newName) },
                        onToggleAi = { isAi ->
                            val updatedName = if (isAi && slot.name.startsWith("Pilot")) {
                                "Bot-${idx + 1}"
                            } else if (!isAi && slot.name.endsWith("-AI")) {
                                "Pilot ${idx + 1}"
                            } else {
                                slot.name
                            }
                            slots[idx] = slot.copy(isAi = isAi, name = updatedName)
                        },
                        onSelectAiPersonality = { personality ->
                            slots[idx] = slot.copy(aiPersonality = personality)
                        },
                        onSelectPawn = { pawn -> slots[idx] = slot.copy(pawn = pawn) },
                    )
                }
            }

            Button(
                onClick = {
                    val configs = activeSlots.map {
                        PlayerSetupConfig(
                            name = it.name,
                            pawn = it.pawn,
                            isAi = it.isAi,
                            aiPersonality = it.aiPersonality,
                        )
                    }
                    onStartGame(configs)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NebulaColors.CyanGlow,
                    contentColor = Color(0xFF041422),
                ),
            ) {
                Text(
                    text = "LAUNCH NEW MISSION",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp,
                )
            }
        }
    }
}

@Composable
private fun SavedMissionsCard(
    saveSlots: Map<Int, SaveSlotSummary>,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
) {
    Surface(
        color = NebulaColors.SpaceSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (saveSlots.isNotEmpty()) 1.5.dp else 1.dp,
            color = if (saveSlots.isNotEmpty()) NebulaColors.SafeEmerald.copy(alpha = 0.7f) else NebulaColors.TileBorder,
        ),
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
                Text(
                    text = "SAVED MISSIONS (SLOTS 1–$SAVE_SLOT_COUNT)",
                    color = NebulaColors.SafeEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "${saveSlots.size}/$SAVE_SLOT_COUNT used",
                    color = NebulaColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            for (slotId in 1..SAVE_SLOT_COUNT) {
                val summary = saveSlots[slotId]
                Surface(
                    color = NebulaColors.SpaceSurfaceHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (summary != null) summary.activePlayerPawn.color.copy(alpha = 0.55f) else NebulaColors.TileBorder.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (summary == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Slot $slotId",
                                color = NebulaColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Empty Slot",
                                color = NebulaColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PawnToken(pawn = summary.activePlayerPawn, size = 34.dp, highlighted = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Slot $slotId • Turn ${summary.turnNumber}" + if (summary.isGameOver) " (Done)" else "",
                                    color = NebulaColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${summary.activePlayerName}'s turn • ${summary.playerCount}P • ${summary.ownedSectorsCount} sectors",
                                    color = NebulaColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = { onDeleteSlot(slotId) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("Del", color = NebulaColors.AlertRose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onLoadSlot(slotId) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NebulaColors.SafeEmerald,
                                    contentColor = Color(0xFF032117),
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text("Continue", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSlotCard(
    index: Int,
    slot: EditableSlot,
    takenByOthers: Set<PawnType>,
    onNameChange: (String) -> Unit,
    onToggleAi: (Boolean) -> Unit,
    onSelectAiPersonality: (AiPersonality) -> Unit,
    onSelectPawn: (PawnType) -> Unit,
) {
    Surface(
        color = NebulaColors.SpaceSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, slot.pawn.color.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PawnToken(pawn = slot.pawn, size = 44.dp, highlighted = true)

                OutlinedTextField(
                    value = slot.name,
                    onValueChange = { if (it.length <= 16) onNameChange(it) },
                    label = { Text("Pilot ${index + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = slot.pawn.color,
                        unfocusedBorderColor = NebulaColors.TileBorder,
                        focusedLabelColor = slot.pawn.accentColor,
                        focusedTextColor = NebulaColors.TextPrimary,
                        unfocusedTextColor = NebulaColors.TextPrimary,
                    ),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = !slot.isAi,
                        onClick = { onToggleAi(false) },
                        label = { Text("Human", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NebulaColors.SafeEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = NebulaColors.SafeEmerald,
                        ),
                    )
                    FilterChip(
                        selected = slot.isAi,
                        onClick = { onToggleAi(true) },
                        label = { Text("AI", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NebulaColors.AnomalyViolet.copy(alpha = 0.25f),
                            selectedLabelColor = NebulaColors.AnomalyViolet,
                        ),
                    )
                }
            }

            // AI Strategy selector (shown only when slot is controlled by AI)
            if (slot.isAi) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "AI TYPE: ${slot.aiPersonality.displayName.uppercase()} — ${slot.aiPersonality.tagline}",
                        color = slot.aiPersonality.accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (personality in AiPersonality.entries) {
                            val selected = slot.aiPersonality == personality
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectAiPersonality(personality) },
                                label = {
                                    Text(
                                        text = personality.displayName,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = personality.accentColor.copy(alpha = 0.22f),
                                    selectedLabelColor = personality.accentColor,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = NebulaColors.TileBorder,
                                    selectedBorderColor = personality.accentColor,
                                ),
                            )
                        }
                    }
                }
            }

            // Pawn Picker Row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PAWN: ${slot.pawn.displayName.uppercase()} — ${slot.pawn.tagline}",
                    color = slot.pawn.accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (pawn in PawnType.entries) {
                        val isSelected = slot.pawn == pawn
                        val isTaken = pawn in takenByOthers
                        Surface(
                            color = when {
                                isSelected -> pawn.color.copy(alpha = 0.22f)
                                isTaken -> NebulaColors.DeepSpace.copy(alpha = 0.4f)
                                else -> NebulaColors.SpaceSurfaceHigh
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = when {
                                    isSelected -> pawn.color
                                    isTaken -> NebulaColors.TileBorder.copy(alpha = 0.35f)
                                    else -> NebulaColors.TileBorder
                                },
                            ),
                            modifier = Modifier
                                .clickable(enabled = !isTaken) { onSelectPawn(pawn) }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.widthIn(min = 44.dp),
                            ) {
                                PawnToken(
                                    pawn = pawn,
                                    size = 30.dp,
                                    highlighted = isSelected,
                                )
                                Text(
                                    text = pawn.displayName.substringBefore(" "),
                                    color = if (isTaken) NebulaColors.TextMuted else NebulaColors.TextSecondary,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
