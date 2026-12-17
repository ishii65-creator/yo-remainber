package com.ishii.geminiyo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishii.geminiyo.R
import com.ishii.geminiyo.data.Friend
import com.ishii.geminiyo.ui.theme.FriendCardPalette
import com.ishii.geminiyo.ui.theme.GeminiDeepIndigo
import com.ishii.geminiyo.ui.theme.GeminiSurface
import com.ishii.geminiyo.ui.theme.GeminiSurfaceVariant

@Composable
fun MainScreen(
    uiState: MainUiState,
    snackbarHostState: SnackbarHostState,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onTapFriend: (Friend) -> Unit,
    onEditMyName: (String) -> Unit,
    onRenameFriend: (Friend, String) -> Unit,
    onDeleteFriend: (Friend) -> Unit,
    onShareInviteText: (String) -> Unit,
    onInviteCodeCopied: () -> Unit,
    onAddFriendRaw: (String, onSuccess: () -> Unit) -> Unit
) {
    var showMyInviteSheet by remember { mutableStateOf(false) }
    var showAddFriendSheet by remember { mutableStateOf(false) }
    var showEditMyNameDialog by remember { mutableStateOf(false) }
    var friendToRename by remember { mutableStateOf<Friend?>(null) }
    var friendToDelete by remember { mutableStateOf<Friend?>(null) }

    Scaffold(
        containerColor = GeminiSurface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopHeaderBar(
                displayName = uiState.profile.displayName,
                onEditNameClick = { showEditMyNameDialog = true },
                onShowQrClick = { showMyInviteSheet = true }
            )
        },
        bottomBar = {
            BottomActionBar(
                onShowMyQrClick = { showMyInviteSheet = true },
                onAddFriendClick = { showAddFriendSheet = true }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (needsNotificationPermission) {
                NotificationPermissionBanner(
                    onRequestClick = onRequestNotificationPermission
                )
            }

            if (uiState.friends.isEmpty()) {
                EmptyFriendsState(
                    onShowMyQrClick = { showMyInviteSheet = true },
                    onAddFriendClick = { showAddFriendSheet = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = uiState.friends,
                        key = { it.topicId }
                    ) { friend ->
                        val phase = uiState.friendPhases[friend.topicId] ?: FriendSendPhase.IDLE
                        FriendYoButton(
                            friend = friend,
                            phase = phase,
                            onTap = { onTapFriend(friend) },
                            onRename = { friendToRename = friend },
                            onDelete = { friendToDelete = friend }
                        )
                    }
                }
            }
        }
    }

    if (showMyInviteSheet) {
        MyInviteSheet(
            displayName = uiState.profile.displayName,
            topicId = uiState.profile.topicId,
            onShareInviteText = onShareInviteText,
            onCopied = onInviteCodeCopied,
            onDismiss = { showMyInviteSheet = false }
        )
    }

    if (showAddFriendSheet) {
        AddFriendSheet(
            onSubmitRawInvite = { raw ->
                onAddFriendRaw(raw) {
                    showAddFriendSheet = false
                }
            },
            onDismiss = { showAddFriendSheet = false }
        )
    }

    if (showEditMyNameDialog) {
        EditNameDialog(
            title = "自分の表示名を変更",
            initialName = uiState.profile.displayName,
            onConfirm = onEditMyName,
            onDismiss = { showEditMyNameDialog = false }
        )
    }

    friendToRename?.let { target ->
        EditNameDialog(
            title = "相手の表示名を変更",
            initialName = target.name,
            onConfirm = { newName -> onRenameFriend(target, newName) },
            onDismiss = { friendToRename = null }
        )
    }

    friendToDelete?.let { target ->
        ConfirmDeleteFriendDialog(
            friend = target,
            onConfirm = { onDeleteFriend(target) },
            onDismiss = { friendToDelete = null }
        )
    }
}

@Composable
private fun TopHeaderBar(
    displayName: String,
    onEditNameClick: () -> Unit,
    onShowQrClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_gemini_mascot),
            contentDescription = "gemini-yo",
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "gemini-yo",
                style = MaterialTheme.typography.titleLarge,
                color = GeminiDeepIndigo
            )
            Surface(
                onClick = onEditNameClick,
                shape = RoundedCornerShape(999.dp),
                color = GeminiSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = displayName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "表示名を編集",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Surface(
            onClick = onShowQrClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = "自分の招待QRコード",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}

@Composable
private fun NotificationPermissionBanner(
    onRequestClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFF3ECFF),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "通知をオンにすると相手からの「Yo!」が届きます",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = GeminiDeepIndigo,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onRequestClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("オンにする", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendYoButton(
    friend: Friend,
    phase: FriendSendPhase,
    onTap: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when (phase) {
            FriendSendPhase.IDLE -> 1f
            FriendSendPhase.SENDING -> 0.96f
            FriendSendPhase.SENT_COOLDOWN -> 1.02f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "friendButtonScale"
    )

    val gradientBrush = remember(friend.colorIndex) {
        FriendCardPalette.brushFor(friend.colorIndex)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .height(92.dp)
            .shadow(
                elevation = if (phase == FriendSendPhase.SENT_COOLDOWN) 12.dp else 6.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color(0x407A63E6),
                spotColor = Color(0x407A63E6)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(brush = gradientBrush)
            .combinedClickable(
                enabled = phase == FriendSendPhase.IDLE,
                onClick = onTap,
                onLongClick = { menuExpanded = true }
            )
            .padding(start = 26.dp, end = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.name,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.9f)) togetherWith fadeOut()
                    },
                    label = "friendPhaseText"
                ) { currentPhase ->
                    val subtitle = when (currentPhase) {
                        FriendSendPhase.IDLE -> "タップして Yo! を送信"
                        FriendSendPhase.SENDING -> "送信中..."
                        FriendSendPhase.SENT_COOLDOWN -> "Yo! を送信しました ✨"
                    }
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith fadeOut()
                },
                label = "friendPhaseBadge"
            ) { currentPhase ->
                when (currentPhase) {
                    FriendSendPhase.IDLE -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = "Yo!",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    FriendSendPhase.SENDING -> {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.White.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.8.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    FriendSendPhase.SENT_COOLDOWN -> {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "送信完了",
                                tint = Color(0xFF6B5CE7),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "メニュー",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("名前を変更") },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("削除", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFriendsState(
    onShowMyQrClick: () -> Unit,
    onAddFriendClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_gemini_mascot),
            contentDescription = null,
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(28.dp))
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "まだ相手が登録されていません",
            style = MaterialTheme.typography.titleLarge,
            color = GeminiDeepIndigo,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "相手のQRコードを読み取るか、\n自分の招待QRを見せてつながりましょう！",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onAddFriendClick,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("友達を追加する", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        FilledTonalButton(
            onClick = onShowMyQrClick,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(Icons.Rounded.QrCode2, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("自分のQRコードを見せる", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BottomActionBar(
    onShowMyQrClick: () -> Unit,
    onAddFriendClick: () -> Unit
) {
    Surface(
        color = Color.White,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = onShowMyQrClick,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("招待する", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onAddFriendClick,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("友達を追加", fontWeight = FontWeight.Bold)
            }
        }
    }
}
