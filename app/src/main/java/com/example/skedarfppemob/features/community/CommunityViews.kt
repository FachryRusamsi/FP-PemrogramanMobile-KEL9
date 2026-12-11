package com.example.skedarfppemob.features.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.journal.MenuChip
import com.example.skedarfppemob.features.journal.RatingIcons
import com.example.skedarfppemob.features.journal.formatRating
import com.example.skedarfppemob.features.profile.CloudAvatar
import com.example.skedarfppemob.model.CloudStatus
import com.example.skedarfppemob.model.CommunityReview
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.theme.Skena

/**
 * "Kata anak skena": rating & ulasan dari semua user SKEDAR untuk satu tempat (real-time
 * dari Firestore), plus siapa yang men-spill tempat ini. Tidak tampil kalau Firebase belum diatur.
 */
@Composable
fun CommunitySection(vm: SkenaViewModel, place: Place, onAuthor: (String) -> Unit) {
    val status by vm.cloudStatus.collectAsStateWithLifecycle()
    if (status is CloudStatus.Disabled) return
    val online = status is CloudStatus.Online
    val allReviews by remember(place.id, online) { vm.reviewsFor(place.id) }.collectAsStateWithLifecycle(emptyList())
    val social by vm.social.collectAsStateWithLifecycle()
    val me = vm.myUid
    // Ulasan akun privat hanya terlihat oleh pengikutnya.
    val reviews = allReviews.filter { !it.authorPrivate || it.uid == me || it.uid in social.following }

    Column(Modifier.fillMaxWidth()) {
        val owner = place.ownerUid
        if (place.ownerName != null && owner != null) {
            Text(
                if (owner == me) "📍 Spill kamu" else "📍 ${place.ownerName}",
                color = Skena.Spill, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onAuthor(owner) }.padding(vertical = 6.dp),
            )
            Spacer(Modifier.height(6.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ULASAN", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            if (!online) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = Skena.TextMuted)
        }
        val rated = reviews.mapNotNull { it.rating }
        if (rated.isNotEmpty() || reviews.any { it.liked }) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (rated.isNotEmpty()) {
                    val avg = rated.average().toFloat()
                    Text(formatRating(avg), color = Skena.TextPrimary, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(6.dp))
                    RatingIcons(avg, 14.dp)
                    Text("  (${rated.size})", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                val likes = reviews.count { it.liked }
                if (likes > 0) {
                    Icon(Icons.Rounded.Favorite, null, tint = Skena.Gigs, modifier = Modifier.size(14.dp))
                    Text(" $likes", color = Skena.Gigs, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (reviews.isEmpty()) {
            Text("—", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        reviews.forEachIndexed { i, r ->
            CommunityReviewItem(r, isMe = r.uid == me, onAuthor = { onAuthor(r.uid) })
            if (i < reviews.lastIndex) HorizontalDivider(color = Skena.Outline)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityReviewItem(r: CommunityReview, isMe: Boolean, onAuthor: () -> Unit, showPlace: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClick = onAuthor)) {
            CloudAvatar(r.authorThumb, null, r.authorName.take(1).uppercase(), 32.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (showPlace) "${if (r.placeType == PlaceType.GIGS) "🎸" else "☕"} ${r.placeName}" else r.authorName + if (isMe) " (kamu)" else "",
                    color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    r.rating?.let { RatingIcons(it, 12.dp); Spacer(Modifier.width(6.dp)) }
                    if (r.liked) { Icon(Icons.Rounded.Favorite, null, tint = Skena.Gigs, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(6.dp)) }
                    Text(
                        (if (showPlace) "" else "@${r.authorHandle} • ") + Format.timeAgo(r.visitedAt ?: r.updatedAt),
                        color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    )
                }
            }
        }
        if (r.favMenu.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                r.favMenu.forEach { MenuChip(it) }
            }
        }
        r.review?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Profil publik user lain: foto, bio, statistik, jurnal & spill-annya. */
@Composable
fun PublicProfileSheet(vm: SkenaViewModel, uid: String, onOpenConnections: ((ConnTab) -> Unit)? = null) {
    val profile by remember(uid) { vm.publicProfile(uid) }.collectAsStateWithLifecycle(null)
    val reviews by remember(uid) { vm.reviewsBy(uid) }.collectAsStateWithLifecycle(emptyList())
    val counts by remember(uid) { vm.followCounts(uid) }.collectAsStateWithLifecycle(0 to 0)
    val social by vm.social.collectAsStateWithLifecycle()
    val spills = remember(uid, profile) { vm.spillsBy(uid) }
    val p = profile

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (p == null) {
            CircularProgressIndicator(Modifier.padding(32.dp).size(24.dp), color = Skena.Accent, strokeWidth = 2.dp)
            return@Column
        }
        val isMe = uid == vm.myUid
        val visible = vm.canSee(uid, p.isPrivate) || social.following.contains(uid)
        CloudAvatar(p.avatarMain, p.avatarPip, p.initials, 112.dp)
        Spacer(Modifier.height(10.dp))
        Text(p.displayName + if (isMe) " (kamu)" else "", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("@${p.handle}", color = Skena.TextMuted, style = MaterialTheme.typography.bodyMedium)
            if (p.isPrivate) Icon(Icons.Rounded.Lock, "Privat", tint = Skena.TextMuted, modifier = Modifier.padding(start = 4.dp).size(14.dp))
            if (!isMe && uid in social.followers) {
                Text(
                    "mengikutimu", color = Skena.Lime, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 8.dp).glass(RoundedCornerShape(50), alpha = 0.5f).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (p.bio.isNotBlank()) {
            Text(p.bio, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        SocialCounts(
            followers = counts.first, following = counts.second, friends = null,
            onClick = if (isMe && onOpenConnections != null) onOpenConnections else null,
        )
        if (!isMe) {
            Spacer(Modifier.height(12.dp))
            FollowButton(vm, p)
        }
        Spacer(Modifier.height(14.dp))
        if (!visible) {
            Column(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.Lock, null, tint = Skena.TextSecondary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(6.dp))
                Text("Akun privat", color = Skena.TextPrimary, style = MaterialTheme.typography.titleMedium)
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("${p.momentCount}", "Momen", Skena.Moment)
            MiniStat("${p.streak}", "Streak", Skena.Accent)
            MiniStat("${p.visitedCount}", "Dikunjungi", Skena.Cafe)
            MiniStat("${p.spillCount}", "Spill", Skena.Spill)
        }

        Spacer(Modifier.height(16.dp))
        if (reviews.isNotEmpty()) Text("JURNAL", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth())
        reviews.forEachIndexed { i, r ->
            CommunityReviewItem(r, isMe = false, onAuthor = {}, showPlace = true)
            if (i < reviews.lastIndex) HorizontalDivider(color = Skena.Outline)
        }

        if (spills.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("SPILL", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.fillMaxWidth())
            spills.take(20).forEach { s ->
                Text(
                    "📍 ${s.gig?.title ?: s.name}" + (s.createdAt?.let { " • ${Format.timeAgo(it)}" } ?: ""),
                    color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.MiniStat(value: String, label: String, color: Color) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Skena.Surface).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = color, style = MaterialTheme.typography.titleMedium)
        Text(label, color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** Status sinkronisasi kecil di bawah nama profil. Tidak tampil kalau Firebase belum diatur. */
@Composable
fun CloudStatusChip(status: CloudStatus, onRetry: () -> Unit, onOpenPublic: () -> Unit) {
    val (color, text) = when (status) {
        CloudStatus.Disabled -> return
        CloudStatus.Connecting -> Skena.TextMuted to "Menyambung…"
        is CloudStatus.Online -> Skena.Spill to "Online"
        is CloudStatus.Error -> Skena.Danger to "Offline • coba lagi"
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Skena.Surface)
            .clickable(enabled = status !is CloudStatus.Connecting) {
                if (status is CloudStatus.Online) onOpenPublic() else onRetry()
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (status is CloudStatus.Error) Icons.Rounded.CloudOff else Icons.Rounded.Cloud, null, tint = color, modifier = Modifier.size(14.dp))
        Text(" $text", color = color, style = MaterialTheme.typography.labelMedium)
    }
}
