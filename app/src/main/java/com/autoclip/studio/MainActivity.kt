package com.autoclip.studio

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.autoclip.studio.ui.*
import com.autoclip.studio.ui.screens.*

@UnstableApi
class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Handle a video shared INTO the app.
        intent?.let { i ->
            if (i.action == android.content.Intent.ACTION_SEND && i.type?.startsWith("video/") == true) {
                (i.getParcelableExtra<Uri>(android.content.Intent.EXTRA_STREAM))?.let { vm.onVideoPicked(it) }
            }
        }

        setContent {
            AutoClipTheme {
                val navController = rememberNavController()
                val toast by vm.toast.collectAsState()
                val context = androidx.compose.ui.platform.LocalContext.current

                val notifPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                LaunchedEffect(toast) {
                    toast?.let {
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                        vm.clearToast()
                    }
                }

                val picker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> uri?.let { vm.onVideoPicked(it); navController.navigate(Screen.Split.route) } }

                Scaffold(
                    bottomBar = { BottomBar(navController) }
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Home.route,
                        modifier = Modifier.padding(padding)
                    ) {
                        composable(Screen.Home.route) { HomeScreen(vm, navController) }
                        composable(Screen.Import.route) {
                            ImportScreen(vm) { picker.launch(arrayOf("video/*")) }
                        }
                        composable(Screen.Split.route) {
                            SplitScreen(vm, navController) { picker.launch(arrayOf("video/*")) }
                        }
                        composable(Screen.Smart.route) { SmartScreen(vm, navController) }
                        composable(Screen.Subtitles.route) { SubtitlesScreen(vm) }
                        composable(Screen.Queue.route) { QueueScreen(vm) }
                        composable(Screen.Publish.route) { PublishScreen(vm) }
                        composable(Screen.Settings.route) { SettingsScreen() }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(navController: androidx.navigation.NavHostController) {
    val items = listOf(
        Screen.Home to Icons.Filled.Home,
        Screen.Import to Icons.Filled.VideoLibrary,
        Screen.Smart to Icons.Filled.AutoAwesome,
        Screen.Queue to Icons.Filled.Downloading,
        Screen.Publish to Icons.Filled.Share,
        Screen.Settings to Icons.Filled.Settings
    )
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { (screen, icon) ->
            NavigationBarItem(
                selected = current?.hierarchy?.any { it.route == screen.route } == true,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(icon, contentDescription = screen.label) },
                label = { Text(screen.label, maxLines = 1) }
            )
        }
    }
}
