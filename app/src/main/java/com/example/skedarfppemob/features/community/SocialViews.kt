package com.example.skedarfppemob.features.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.explore.FilterPill
import com.example.skedarfppemob.features.explore.fieldColors
import com.example.skedarfppemob.features.profile.CloudAvatar
import com.example.skedarfppemob.model.FollowState
import com.example.skedarfppemob.model.PublicProfile
import com.example.skedarfppemob.model.Social
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.delay

enum class ConnTab(val label: String) {
    FRIENDS("Teman"), FOLLOWERS("Pengikut"), FOLLOWING("Mengikuti"), REQUESTS("Permintaan");

    fun ids(s: Social): Set<String> = when (this) {
        FRIENDS -> s.friends
        FOLLOWERS -> s.followers
        FOLLOWING -> s.following + s.requested
        REQUESTS -> s.requests
    }
}

/** Ikuti / Mengikuti / Diminta / Ikuti balik. */
@Composable
fun FollowButton(vm: SkenaViewModel, target: PublicProfile, compact: Boolean = false) {
    val social by vm.social.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    if (target.uid == vm.myUid) return
    val state = social.stateOf(target.uid)
    val (label, filled) = when (state) {
        FollowState.FOLLOWING -> (if (target.uid in social.followers) "Teman ✓" else "Mengikuti") to false
        FollowState.REQUESTED -> "Diminta" to false
        FollowState.NONE -> (if (target.uid in social.followers) "Ikuti balik" else "Ikuti") to true
    }
    PillButton(label, filled, compact) {
        haptics.click()
        if (state == FollowState.NONE) vm.follow(target) else vm.unfollow(target.uid)
    }
}

@Composable
fun PillButton(label: String, filled: Boolean, compact: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        color = if (filled) Color.White else Skena.TextPrimary,
        style = MaterialTheme.typography.labelLarge, maxLines = 1,
        modifier = Modifier
            .then(if (filled) Modifier.clip(shape).background(Skena.Accent) else Modifier.glass(shape))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 22.dp, vertical = if (compact) 7.dp else 10.dp),
    )
}

/** Angka pengikut / mengikuti / teman yang bisa diketuk. */
@Composable
fun SocialCounts(
    followers: Int,
    following: Int,
    friends: Int?,
    requests: Int = 0,
    onClick: ((ConnTab) -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CountChip(followers, "pengikut", dot = requests > 0) { onClick?.invoke(if (requests > 0) ConnTab.REQUESTS else ConnTab.FOLLOWERS) }
        CountChip(following, "mengikuti") { onClick?.invoke(ConnTab.FOLLOWING) }
        if (friends != null) CountChip(friends, "teman") { onClick?.invoke(ConnTab.FRIENDS) }
    }
}

@Composable
private fun RowScope.CountChip(value: Int, label: String, dot: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.weight(1f).glass(RoundedCornerShape(18.dp), alpha = 0.55f).clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", color = Skena.TextPrimary, style = MaterialTheme.typography.titleLarge)
            Text(label.uppercase(), color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(8.dp).clip(RoundedCornerShape(50)).background(Skena.Lime))
    }
}

/** Daftar teman / pengikut / mengikuti / permintaan + cari user lewat @username. */
@Composable
fun ConnectionsSheet(vm: SkenaViewModel, start: ConnTab, onOpenProfile: (String) -> Unit) {
    val social by vm.social.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var tab by remember { mutableStateOf(start) }
    var query by remember { mutableStateOf("") }

    val ids = tab.ids(social).toList()
    val profiles by produceState<List<PublicProfile>?>(null, ids) { value = vm.profiles(ids).sortedBy { it.displayName.lowercase() } }
    val results by produceState<List<PublicProfile>?>(null, query) {
        if (query.isBlank()) { value = null; return@produceState }
        delay(350)
        value = vm.searchUsers(query)
    }

    Column(
        Modifier.fillMaxWidth().heightIn(min = 420.dp).verticalScroll(rememberScrollState())
            .imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)
    ) {
        OutlinedTextField(
            query, { query = it.take(24) }, singleLine = true,
            placeholder = { Text("Cari @username", color = Skena.TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Skena.TextMuted) },
            colors = fieldColors(), shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        val found = results
        if (found != null) {
            if (found.isEmpty()) Empty("Tidak ditemukan")
            found.forEach { p -> PersonRow(p, onClick = { onOpenProfile(p.uid) }) { FollowButton(vm, p, compact = true) } }
            return@Column
        }

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConnTab.entries.forEach { t ->
                val n = t.ids(social).size
                if (t != ConnTab.REQUESTS || n > 0) FilterPill("${t.label} $n", selected = tab == t) { haptics.tick(); tab = t }
            }
        }
        Spacer(Modifier.height(8.dp))

        val list = profiles
        when {
            list == null -> Empty("Memuat…")
            list.isEmpty() -> Empty("Kosong")
            else -> list.forEach { p ->
                PersonRow(p, onClick = { onOpenProfile(p.uid) }) {
                    if (tab == ConnTab.REQUESTS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillButton("Terima", filled = true, compact = true) { haptics.success(); vm.acceptFollower(p.uid) }
                            PillButton("Tolak", filled = false, compact = true) { haptics.tick(); vm.removeFollower(p.uid) }
                        }
                    } else FollowButton(vm, p, compact = true)
                }
            }
        }
    }
}

@Composable
fun PersonRow(p: PublicProfile, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloudAvatar(p.avatarMain, null, p.initials, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.displayName, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("@${p.handle}", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                if (p.isPrivate) Icon(Icons.Rounded.Lock, "Privat", tint = Skena.TextMuted, modifier = Modifier.padding(start = 4.dp).size(12.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun Empty(text: String) {
    Text(text, color = Skena.TextMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp))
}
