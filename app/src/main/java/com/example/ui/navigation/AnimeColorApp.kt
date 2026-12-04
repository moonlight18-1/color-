package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.ColoringDifficulty
import com.example.data.repository.AnimeRepository
import com.example.ui.screens.ColoringScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.MyWorksScreen
import com.example.ui.viewmodel.ColoringViewModel
import com.example.ui.viewmodel.GalleryViewModel

object AnimeRoutes {
    const val GALLERY = "gallery"
    const val MY_WORKS = "my_works"
    const val COLORING = "coloring/{artworkId}/{difficulty}"

    fun coloringRoute(artworkId: String, difficulty: ColoringDifficulty): String {
        return "coloring/${Uri.encode(artworkId)}/${difficulty.name}"
    }
}

@Composable
fun AnimeColorApp() {
    val context = LocalContext.current.applicationContext
    val database = remember { AppDatabase.getInstance(context) }
    val repository = remember { AnimeRepository(context, database.artworkProgressDao()) }
    val preferencesRepository = remember { UserPreferencesRepository(context) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevelRoute = currentDestination?.route == AnimeRoutes.GALLERY ||
        currentDestination?.route == AnimeRoutes.MY_WORKS

    val galleryViewModel: GalleryViewModel = viewModel(
        factory = GalleryViewModel.Factory(repository)
    )

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openColoring: (String, ColoringDifficulty) -> Unit = { artworkId, difficulty ->
        navController.navigate(AnimeRoutes.coloringRoute(artworkId, difficulty))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevelRoute && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        val onGallery = currentDestination?.hierarchy?.any { it.route == AnimeRoutes.GALLERY } == true
                        val onMyWorks = currentDestination?.hierarchy?.any { it.route == AnimeRoutes.MY_WORKS } == true

                        NavigationBarItem(
                            selected = onGallery,
                            onClick = { navigateToTab(AnimeRoutes.GALLERY) },
                            icon = {
                                Icon(
                                    imageVector = if (onGallery) Icons.Rounded.Palette else Icons.Outlined.Palette,
                                    contentDescription = stringResource(R.string.nav_gallery)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_gallery)) },
                            modifier = Modifier.testTag("nav_gallery")
                        )

                        NavigationBarItem(
                            selected = onMyWorks,
                            onClick = { navigateToTab(AnimeRoutes.MY_WORKS) },
                            icon = {
                                Icon(
                                    imageVector = if (onMyWorks) Icons.Rounded.CollectionsBookmark else Icons.Outlined.CollectionsBookmark,
                                    contentDescription = stringResource(R.string.nav_my_works)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_my_works)) },
                            modifier = Modifier.testTag("nav_my_works")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useNavigationRail) {
                    val onGallery = currentDestination?.hierarchy?.any { it.route == AnimeRoutes.GALLERY } == true
                    val onMyWorks = currentDestination?.hierarchy?.any { it.route == AnimeRoutes.MY_WORKS } == true

                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationRailItem(
                            selected = onGallery,
                            onClick = { navigateToTab(AnimeRoutes.GALLERY) },
                            icon = {
                                Icon(
                                    imageVector = if (onGallery) Icons.Rounded.Palette else Icons.Outlined.Palette,
                                    contentDescription = stringResource(R.string.nav_gallery)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_gallery)) },
                            modifier = Modifier.testTag("rail_gallery")
                        )
                        NavigationRailItem(
                            selected = onMyWorks,
                            onClick = { navigateToTab(AnimeRoutes.MY_WORKS) },
                            icon = {
                                Icon(
                                    imageVector = if (onMyWorks) Icons.Rounded.CollectionsBookmark else Icons.Outlined.CollectionsBookmark,
                                    contentDescription = stringResource(R.string.nav_my_works)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_my_works)) },
                            modifier = Modifier.testTag("rail_my_works")
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AnimeRoutes.GALLERY,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AnimeRoutes.GALLERY) {
                        GalleryScreen(
                            viewModel = galleryViewModel,
                            onOpenArtwork = openColoring
                        )
                    }

                    composable(AnimeRoutes.MY_WORKS) {
                        MyWorksScreen(
                            viewModel = galleryViewModel,
                            onOpenArtwork = openColoring,
                            onBrowseGallery = { navigateToTab(AnimeRoutes.GALLERY) }
                        )
                    }

                    composable(
                        route = AnimeRoutes.COLORING,
                        arguments = listOf(
                            navArgument("artworkId") { type = NavType.StringType },
                            navArgument("difficulty") { type = NavType.StringType }
                        )
                    ) { entry ->
                        val artworkId = entry.arguments?.getString("artworkId") ?: ""
                        val difficultyName = entry.arguments?.getString("difficulty") ?: ColoringDifficulty.CLASSIC.name
                        val coloringViewModel: ColoringViewModel = viewModel(
                            key = "${artworkId}_${difficultyName}",
                            factory = ColoringViewModel.Factory(
                                appContext = context,
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                artworkId = artworkId,
                                difficultyName = difficultyName
                            )
                        )
                        ColoringScreen(
                            viewModel = coloringViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
