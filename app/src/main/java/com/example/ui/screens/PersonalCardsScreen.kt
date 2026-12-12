package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.data.model.PersonalCard
import com.example.ui.theme.VaultEmerald
import com.example.ui.viewmodel.DocumentViewModel
import java.io.File

// Luxury Apple Wallet card gradient presets
private val CardGradients = listOf(
    // 0: Space Black Titanium
    Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF030712))),
    // 1: Deep Sapphire Navy
    Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF1E293B), Color(0xFF0F172A))),
    // 2: Emerald Obsidian
    Brush.linearGradient(listOf(Color(0xFF065F46), Color(0xFF064E3B), Color(0xFF022C22))),
    // 3: Royal Amethyst
    Brush.linearGradient(listOf(Color(0xFF581C87), Color(0xFF3B0764), Color(0xFF1E1B4B))),
    // 4: Warm Bronze Onyx
    Brush.linearGradient(listOf(Color(0xFF78350F), Color(0xFF451A03), Color(0xFF1C1917)))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalCardsScreen(
    viewModel: DocumentViewModel,
    onNavigateBack: () -> Unit
) {
    val personalCards by viewModel.personalCards.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<PersonalCard?>(null) }
    var cardToDelete by remember { mutableStateOf<PersonalCard?>(null) }

    // Active expanded card in Apple Wallet style (null means all cards stacked in cascade)
    var expandedCardId by remember { mutableStateOf<String?>(null) }

    // Handle back button: if a card is expanded, collapse back to stack first
    BackHandler {
        if (expandedCardId != null) {
            expandedCardId = null
        } else {
            onNavigateBack()
        }
    }

    // Photo picker target: Pair<cardId, isFront: Boolean>
    var photoTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && photoTarget != null) {
            val (cardId, isFront) = photoTarget!!
            if (isFront) {
                viewModel.savePersonalCardFrontImage(cardId, uri)
            } else {
                viewModel.savePersonalCardBackImage(cardId, uri)
            }
        }
        photoTarget = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Personal Card's",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${personalCards.size} ${if (personalCards.size == 1) "Card" else "Cards"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (expandedCardId != null) {
                                expandedCardId = null
                            } else {
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (expandedCardId != null) {
                        TextButton(
                            onClick = { expandedCardId = null },
                            modifier = Modifier.testTag("done_collapse_button")
                        ) {
                            Text(
                                text = "Done",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_card_action_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Card",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (expandedCardId == null) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_card_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Card")
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (personalCards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyCardsPlaceholder(onAddClick = { showAddDialog = true })
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Header hint banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (expandedCardId == null) "Wallet Stack • Tap card to open" else "Card Details",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (expandedCardId != null) {
                            TextButton(
                                onClick = { expandedCardId = null },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Collapse Stack", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (expandedCardId == null) {
                        // ==========================================
                        // APPLE WALLET OVERLAPPING CASCADE STACK
                        // ==========================================
                        AppleWalletStackedCards(
                            cards = personalCards,
                            onCardClick = { card ->
                                expandedCardId = card.id
                            },
                            onDeleteCardClick = { card ->
                                cardToDelete = card
                            }
                        )
                    } else {
                        // ==========================================
                        // EXPANDED CARD DETAIL VIEW WITH STACK PEEK
                        // ==========================================
                        val activeCard = personalCards.firstOrNull { it.id == expandedCardId }
                        if (activeCard != null) {
                            ExpandedAppleWalletCard(
                                card = activeCard,
                                slotIndex = personalCards.indexOfFirst { it.id == activeCard.id }.coerceAtLeast(0),
                                onCollapse = { expandedCardId = null },
                                onEditClick = { editingCard = activeCard },
                                onDeleteCardClick = { cardToDelete = activeCard },
                                onFrontImageClick = { path ->
                                    viewModel.openFullScreenPreview("${activeCard.title} - Front Side", path)
                                },
                                onBackImageClick = { path ->
                                    viewModel.openFullScreenPreview("${activeCard.title} - Back Side", path)
                                },
                                onUploadFrontClick = {
                                    photoTarget = Pair(activeCard.id, true)
                                    viewModel.suppressNextBackgroundLock()
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onUploadBackClick = {
                                    photoTarget = Pair(activeCard.id, false)
                                    viewModel.suppressNextBackgroundLock()
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onDeleteFrontClick = {
                                    viewModel.deletePersonalCardFrontImage(activeCard.id)
                                },
                                onDeleteBackClick = {
                                    viewModel.deletePersonalCardBackImage(activeCard.id)
                                }
                            )

                            // Other cards peeking at bottom of expanded view
                            val otherCards = personalCards.filter { it.id != expandedCardId }
                            if (otherCards.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = "Other Cards in Wallet",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    otherCards.forEach { card ->
                                        MiniWalletCardPeek(
                                            card = card,
                                            slotIndex = personalCards.indexOfFirst { it.id == card.id }.coerceAtLeast(0),
                                            onClick = { expandedCardId = card.id }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Add Card Dialog
    if (showAddDialog) {
        AddOrEditCardDialog(
            initialTitle = "",
            initialCardNumber = "",
            initialNotes = "",
            isEditing = false,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, number, notes ->
                viewModel.addPersonalCard(title, number, notes)
                showAddDialog = false
            }
        )
    }

    // Edit Card Dialog
    editingCard?.let { card ->
        AddOrEditCardDialog(
            initialTitle = card.title,
            initialCardNumber = card.cardNumber,
            initialNotes = card.notes,
            isEditing = true,
            onDismiss = { editingCard = null },
            onConfirm = { title, number, notes ->
                viewModel.updatePersonalCardDetails(card.id, title, number, notes)
                editingCard = null
            }
        )
    }

    // Delete Card Confirmation Dialog
    cardToDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { cardToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
            },
            title = { Text("Delete '${card.title}'?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will permanently remove this card and all its stored images from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePersonalCard(card.id)
                        if (expandedCardId == card.id) {
                            expandedCardId = null
                        }
                        cardToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_card_button")
                ) {
                    Text("Delete Card")
                }
            },
            dismissButton = {
                TextButton(onClick = { cardToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Authentic Apple Wallet style stacked / cascading card layout.
 * Cards are layered on top of each other with a vertical offset, showing
 * the prominent top header of each card and an elevated drop shadow.
 */
@Composable
fun AppleWalletStackedCards(
    cards: List<PersonalCard>,
    onCardClick: (PersonalCard) -> Unit,
    onDeleteCardClick: (PersonalCard) -> Unit
) {
    // Stack container height dynamically calculated:
    // First card takes 200dp, each subsequent card adds 76dp of visible cascading peek
    val peekHeight = 78.dp
    val totalHeight = 210.dp + peekHeight * (cards.size - 1).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .padding(top = 4.dp)
    ) {
        cards.forEachIndexed { index, card ->
            val gradient = CardGradients[index % CardGradients.size]
            val yOffset = peekHeight * index

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = yOffset)
                    .zIndex(index.toFloat())
                    .shadow(
                        elevation = (4 + index * 3).dp,
                        shape = RoundedCornerShape(20.dp),
                        clip = false
                    )
            ) {
                AppleWalletCardItem(
                    card = card,
                    slotIndex = index,
                    gradient = gradient,
                    onClick = { onCardClick(card) },
                    onDeleteClick = { onDeleteCardClick(card) }
                )
            }
        }
    }
}

/**
 * Single Apple Wallet card item rendered inside the cascading stack.
 */
@Composable
fun AppleWalletCardItem(
    card: PersonalCard,
    slotIndex: Int,
    gradient: Brush,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(205.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(gradient)
            .clickable { onClick() }
            .testTag("wallet_card_${card.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle ambient glossy radial reflection in top-left
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                        ),
                        CircleShape
                    )
                    .offset(x = (-30).dp, y = (-40).dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Card Title, Chip/Contactless, and Ultra-Compact Delete Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CreditCard,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "PERSONAL CARD • 0${slotIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.65f),
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Contactless,
                            contentDescription = "Contactless",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        // Ultra-compact minimalist delete button
                        CompactDeleteIconButton(
                            onClick = onDeleteClick,
                            contentDescription = "Delete ${card.title}",
                            testTag = "delete_card_button_${card.id}"
                        )
                    }
                }

                // Middle section: Masked/Formatted Card Number
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    val formattedNumber = if (card.cardNumber.isNotBlank()) {
                        card.cardNumber
                    } else {
                        "•••• •••• •••• 00${slotIndex + 1}"
                    }
                    Text(
                        text = formattedNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                // Bottom row: Status badge & mini preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (card.isComplete) VaultEmerald else Color(0xFFFBBF24),
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = card.statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    if (!card.frontImagePath.isNullOrEmpty() && File(card.frontImagePath).exists()) {
                        AsyncImage(
                            model = File(card.frontImagePath),
                            contentDescription = "Card thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 46.dp, height = 30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        )
                    } else {
                        Text(
                            text = "Tap to open",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full expanded view of a selected card with Front & Back side inspection,
 * zoomable preview, and compact minimalist controls.
 */
@Composable
fun ExpandedAppleWalletCard(
    card: PersonalCard,
    slotIndex: Int,
    onCollapse: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteCardClick: () -> Unit,
    onFrontImageClick: (String) -> Unit,
    onBackImageClick: (String) -> Unit,
    onUploadFrontClick: () -> Unit,
    onUploadBackClick: () -> Unit,
    onDeleteFrontClick: () -> Unit,
    onDeleteBackClick: () -> Unit
) {
    val gradient = CardGradients[slotIndex % CardGradients.size]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Apple Wallet Card Banner
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(gradient)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Background ambient glow
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent)
                            ),
                            CircleShape
                        )
                        .offset(x = (-40).dp, y = (-40).dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar: Card Name, Slot Index, Edit icon, Compact Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = card.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "CARD • ${slotIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.7f),
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Edit Details button
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { onEditClick() }
                                    .testTag("edit_card_button_${card.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Card",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Ultra-compact minimalist delete button for card
                            CompactDeleteIconButton(
                                onClick = onDeleteCardClick,
                                contentDescription = "Delete Card",
                                testTag = "delete_card_button_${card.id}"
                            )
                        }
                    }

                    // Card Number
                    Column {
                        val num = if (card.cardNumber.isNotBlank()) card.cardNumber else "•••• •••• •••• 00${slotIndex + 1}"
                        Text(
                            text = num,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.5.sp,
                            color = Color.White
                        )
                        if (card.notes.isNotBlank()) {
                            Text(
                                text = card.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    // Bottom info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = card.statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (card.isComplete) VaultEmerald else Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.Contactless,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // Side-by-side or stacked Front & Back Image Slots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AppleWalletSideSlot(
                    label = "Front Side",
                    imagePath = card.frontImagePath,
                    onImageClick = onFrontImageClick,
                    onUploadClick = onUploadFrontClick,
                    onDeleteClick = onDeleteFrontClick
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                AppleWalletSideSlot(
                    label = "Back Side",
                    imagePath = card.backImagePath,
                    onImageClick = onBackImageClick,
                    onUploadClick = onUploadBackClick,
                    onDeleteClick = onDeleteBackClick
                )
            }
        }
    }
}

/**
 * Compact side slot for Front / Back image with minimal, clean delete button.
 */
@Composable
fun AppleWalletSideSlot(
    label: String,
    imagePath: String?,
    onImageClick: (String) -> Unit,
    onUploadClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header with label and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!imagePath.isNullOrEmpty() && File(imagePath).exists()) {
                    // Extremely small, minimalist compact delete button for this side
                    CompactDeleteIconButton(
                        onClick = onDeleteClick,
                        contentDescription = "Delete $label",
                        testTag = "delete_${label.lowercase().replace(" ", "_")}"
                    )
                }
            }

            // Image Preview or Upload Placeholder
            if (!imagePath.isNullOrEmpty() && File(imagePath).exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.58f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onImageClick(imagePath) }
                ) {
                    AsyncImage(
                        model = File(imagePath),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Zoom Pill
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "Zoom",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White
                            )
                        }
                    }
                }

                // Change Image button (clean & neat)
                OutlinedButton(
                    onClick = onUploadClick,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.58f)
                        .clickable { onUploadClick() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Add $label",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Add $label",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Minimalist peeking card preview inside the expanded screen to allow
 * quick switching between cards in Apple Wallet style.
 */
@Composable
fun MiniWalletCardPeek(
    card: PersonalCard,
    slotIndex: Int,
    onClick: () -> Unit
) {
    val gradient = CardGradients[slotIndex % CardGradients.size]

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(gradient)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CreditCard,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.3f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "Tap to switch",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Extremely small, minimalist, and compact delete button.
 * Uses a tiny 28dp pill/circle with a 13dp red icon and subtle outline,
 * making it unobtrusive, neat, and elegant while maintaining standard touch feedback.
 */
@Composable
fun CompactDeleteIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String = "compact_delete_button"
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun EmptyCardsPlaceholder(onAddClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Style,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Apple Wallet Style Vault",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Add unlimited custom personal cards (Work ID, Insurance, Gym Pass, Library Card, Membership, etc.) to see them cascade gracefully in an authentic Apple Wallet card stack.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("empty_add_card_button")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add First Card to Wallet")
            }
        }
    }
}

@Composable
fun AddOrEditCardDialog(
    initialTitle: String,
    initialCardNumber: String,
    initialNotes: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, cardNumber: String, notes: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var cardNumber by remember { mutableStateOf(initialCardNumber) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEditing) "Edit Card Details" else "Add New Personal Card")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Card Name / Title *") },
                    placeholder = { Text("e.g. Work ID, Gym Card, Insurance") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_title_input")
                )

                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it },
                    label = { Text("Card / Member Number (Optional)") },
                    placeholder = { Text("e.g. EMP-4091") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_number_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Expiry Date (Optional)") },
                    placeholder = { Text("e.g. Valid thru 2029") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        if (title.isBlank()) "Personal Card" else title,
                        cardNumber,
                        notes
                    )
                },
                modifier = Modifier.testTag("save_card_dialog_button")
            ) {
                Text(if (isEditing) "Save Changes" else "Add Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
