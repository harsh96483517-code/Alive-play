package com.aliveplay.tv.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aliveplay.tv.ui.developer.DeveloperScreen
import com.aliveplay.tv.ui.folders.FoldersScreen
import com.aliveplay.tv.ui.home.HomeScreen
import com.aliveplay.tv.ui.library.LibraryScreen
import com.aliveplay.tv.ui.network.NetworkBrowseScreen
import com.aliveplay.tv.ui.network.NetworkScreen
import com.aliveplay.tv.ui.player.PlayerScreen
import com.aliveplay.tv.ui.settings.CodecReportScreen
import com.aliveplay.tv.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library?mode={mode}&folderId={folderId}"
    const val FOLDERS = "folders"
    const val NETWORK = "network"
    const val BROWSE = "browse/{connId}"
    const val SETTINGS = "settings"
    const val CODECS = "codecs"
    const val DEVELOPER = "developer"
    const val PLAYER = "player?videoId={videoId}&url={url}&title={title}&connId={connId}"

    fun library(mode: String, folderId: Long = -1L) = "library?mode=$mode&folderId=$folderId"
    fun browse(connId: Long) = "browse/$connId"
    fun player(videoId: Long) = "player?videoId=$videoId&url=&title=&connId=-1"
    fun playUrl(url: String, title: String, connId: Long) =
        "player?videoId=-1&url=${Uri.encode(url)}&title=${Uri.encode(title)}&connId=$connId"
}

@Composable
fun AliveNavHost() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val play: (Long) -> Unit = { nav.navigate(Routes.player(it)) }

    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f) },
        popExitTransition = { fadeOut(tween(200)) },
    ) {
        composable(Routes.HOME) { HomeScreen(onNavigate = { nav.navigate(it) }, onPlay = play) }
        composable(
            Routes.LIBRARY,
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType; defaultValue = "ALL" },
                navArgument("folderId") { type = NavType.LongType; defaultValue = -1L },
            ),
        ) { LibraryScreen(onPlay = play) }
        composable(Routes.FOLDERS) { FoldersScreen(onBrowse = { nav.navigate(Routes.library("FOLDER", it)) }) }
        composable(Routes.NETWORK) {
            NetworkScreen(
                onBrowse = { nav.navigate(Routes.browse(it)) },
                onPlayUrl = { url, title, id -> nav.navigate(Routes.playUrl(url, title, id)) },
            )
        }
        composable(
            Routes.BROWSE,
            arguments = listOf(navArgument("connId") { type = NavType.LongType }),
        ) { NetworkBrowseScreen(onBack = back, onPlayUrl = { url, title, id -> nav.navigate(Routes.playUrl(url, title, id)) }) }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onCodecs = { nav.navigate(Routes.CODECS) },
                onNetwork = { nav.navigate(Routes.NETWORK) },
                onDeveloper = { nav.navigate(Routes.DEVELOPER) },
            )
        }
        composable(Routes.CODECS) { CodecReportScreen() }
        composable(Routes.DEVELOPER) { DeveloperScreen(onCodecs = { nav.navigate(Routes.CODECS) }) }
        composable(
            Routes.PLAYER,
            arguments = listOf(
                navArgument("videoId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                navArgument("connId") { type = NavType.LongType; defaultValue = -1L },
            ),
        ) { PlayerScreen(onExit = back) }
    }
}
