package com.example.skedarfppemob.model

/** Satu relasi follow di Firestore: follows/{from}_{to}. */
data class FollowEdge(
    val from: String,
    val to: String,
    /** true = sudah diterima; false = masih menunggu persetujuan (akun privat). */
    val accepted: Boolean,
    val createdAt: Long,
)

enum class FollowState { NONE, REQUESTED, FOLLOWING }

/** Ringkasan relasi sosial milik user yang sedang login. */
data class Social(
    val following: Set<String> = emptySet(),   // aku ikuti (diterima)
    val requested: Set<String> = emptySet(),   // aku minta ikuti (menunggu)
    val followers: Set<String> = emptySet(),   // mengikuti aku (diterima)
    val requests: Set<String> = emptySet(),    // minta ikuti aku (menunggu)
) {
    /** Teman = saling mengikuti. */
    val friends: Set<String> get() = following intersect followers

    fun stateOf(uid: String) = when (uid) {
        in following -> FollowState.FOLLOWING
        in requested -> FollowState.REQUESTED
        else -> FollowState.NONE
    }
}

/** Pengaturan aplikasi (disimpan lokal di HP). */
data class AppSettings(
    val privateAccount: Boolean = false,
    val haptics: Boolean = true,
    val animatedBackground: Boolean = true,
    val darkMap: Boolean = true,
    val showOthersSpills: Boolean = true,
)
