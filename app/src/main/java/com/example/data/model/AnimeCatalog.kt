package com.example.data.model

/**
 * Curated catalog of bundled anime character illustrations.
 * Add new anime PNG/JPG files to app/src/main/assets/anime_pages/ and register them here.
 */
object AnimeCatalog {
    val bundledArtworks: List<AnimeArtwork> = listOf(
        AnimeArtwork(
            id = "anime_02_wisteria_water",
            title = "Wisteria Reflections",
            subtitle = "Silver Hair & Blossoming Water",
            category = AnimeCategory.FANTASY,
            assetPath = "anime_pages/02_wisteria_water.png",
            recommendedDifficulty = ColoringDifficulty.CLASSIC,
            tags = listOf("Wisteria", "Water", "Fantasy")
        ),
        AnimeArtwork(
            id = "anime_01_rainy_sailor",
            title = "Rainy Day Sailor",
            subtitle = "Summer Drizzle & Swim Goggles",
            category = AnimeCategory.SCHOOL,
            assetPath = "anime_pages/01_rainy_sailor.png",
            recommendedDifficulty = ColoringDifficulty.CLASSIC,
            tags = listOf("Sailor Uniform", "Rain", "Portrait")
        )
    )

    fun findById(id: String): AnimeArtwork? = bundledArtworks.firstOrNull { it.id == id }
}
