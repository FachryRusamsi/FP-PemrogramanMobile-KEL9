package com.example.skedarfppemob.model

data class Place(
    val id: String,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val type: PlaceType
)

enum class PlaceType {
    COFFEE_SHOP,
    GIGS
}
