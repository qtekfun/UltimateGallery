package com.alforjadigital.ultimategallery.navigation

import android.app.WallpaperManager
import android.content.Intent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alforjadigital.ultimategallery.R
import com.alforjadigital.ultimategallery.core.ui.LocalNavAnimatedScope
import com.alforjadigital.ultimategallery.core.ui.LocalSharedTransitionScope
import com.alforjadigital.ultimategallery.data.media.MediaAccessLevel
import com.alforjadigital.ultimategallery.domain.MediaItem
import com.alforjadigital.ultimategallery.feature.edit.CropRotateScreen
import com.alforjadigital.ultimategallery.feature.export.ExportProgressScreen
import com.alforjadigital.ultimategallery.feature.gallery.FolderScreen
import com.alforjadigital.ultimategallery.feature.gallery.HomeScreen
import com.alforjadigital.ultimategallery.feature.onboarding.AccessActions
import com.alforjadigital.ultimategallery.feature.photoedit.PhotoEditorScreen
import com.alforjadigital.ultimategallery.feature.settings.AboutScreen
import com.alforjadigital.ultimategallery.feature.settings.AppFoldersSettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.AppearanceSettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.BackupSettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.EditSettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.ExportDefaultsScreen
import com.alforjadigital.ultimategallery.feature.settings.FoldersSettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.SettingsScreen
import com.alforjadigital.ultimategallery.feature.settings.settingsEntries
import com.alforjadigital.ultimategallery.feature.viewer.ViewerScreen
import com.alforjadigital.ultimategallery.feature.wallpaper.WallpaperScreen
import com.alforjadigital.ultimategallery.feature.watermark.WatermarkEditorScreen

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(accessLevel: MediaAccessLevel, accessActions: AccessActions, modifier: Modifier = Modifier) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val wallpaperAvailable = remember(context) {
        val manager = WallpaperManager.getInstance(context)
        manager.isWallpaperSupported && manager.isSetWallpaperAllowed
    }
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(navController = nav, startDestination = Routes.HOME, modifier = modifier) {
                destination(Routes.HOME) {
                    HomeScreen(
                        accessLevel = accessLevel,
                        accessActions = accessActions,
                        pickMode = false,
                        onOpenFolder = { nav.navigate(Routes.folder(it.bucketId, it.name)) },
                        onStartWatermark = { nav.navigate(Routes.PICKER) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onBack = {}
                    )
                }
                destination(Routes.PICKER) {
                    HomeScreen(
                        accessLevel = accessLevel,
                        accessActions = accessActions,
                        pickMode = true,
                        onOpenFolder = { nav.navigate(Routes.folder(it.bucketId, it.name, pick = true)) },
                        onStartWatermark = {},
                        onOpenSettings = {},
                        onBack = { nav.popBackStack() }
                    )
                }
                destination(
                    Routes.FOLDER,
                    arguments = listOf(
                        navArgument("bucketId") { type = NavType.LongType },
                        navArgument("name") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("pick") {
                            type = NavType.BoolType
                            defaultValue = false
                        }
                    )
                ) {
                    FolderScreen(
                        onBack = { nav.popBackStack() },
                        onOpenMedia = { item, _ -> nav.navigate(Routes.viewer(item.bucketId, item.id)) },
                        onWatermark = { nav.navigate(Routes.WATERMARK) },
                        onShare = { items -> share(context, items) }
                    )
                }
                destination(
                    Routes.VIEWER,
                    arguments = listOf(
                        navArgument("bucketId") { type = NavType.LongType },
                        navArgument("mediaId") { type = NavType.LongType }
                    )
                ) {
                    ViewerScreen(
                        onBack = { nav.popBackStack() },
                        onWatermark = { nav.navigate(Routes.WATERMARK) },
                        onShare = { item -> share(context, listOf(item)) },
                        onEdit = { item -> nav.navigate(Routes.edit(item.id)) },
                        onPhotoEdit = { item -> nav.navigate(Routes.photoEdit(item.id)) },
                        onSetWallpaper = if (wallpaperAvailable) ({ item -> nav.navigate(Routes.wallpaper(item.id)) }) else null,
                        onUseAs = { item -> useAs(context, item) }
                    )
                }
                destination(Routes.WALLPAPER, arguments = listOf(navArgument("mediaId") { type = NavType.LongType })) {
                    WallpaperScreen(onBack = { nav.popBackStack() })
                }
                destination(Routes.EDIT, arguments = listOf(navArgument("mediaId") { type = NavType.LongType })) {
                    CropRotateScreen(onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
                }
                destination(Routes.PHOTO_EDIT, arguments = listOf(navArgument("mediaId") { type = NavType.LongType })) {
                    PhotoEditorScreen(onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
                }
                destination(Routes.WATERMARK) {
                    WatermarkEditorScreen(
                        onBack = { nav.popBackStack() },
                        onExportStarted = { jobId -> nav.navigate(Routes.export(jobId)) }
                    )
                }
                destination(Routes.EXPORT, arguments = listOf(navArgument("jobId") { type = NavType.StringType })) {
                    ExportProgressScreen(
                        onDone = { nav.popBackStack(Routes.HOME, inclusive = false) },
                        onOpenFolder = { folder ->
                            nav.popBackStack(Routes.HOME, inclusive = false)
                            nav.navigate(Routes.folder(folder.bucketId, folder.name))
                        }
                    )
                }
                destination(Routes.SETTINGS) {
                    SettingsScreen(
                        entries = settingsEntries(
                            onAppearance = { nav.navigate(Routes.SETTINGS_APPEARANCE) },
                            onFolders = { nav.navigate(Routes.SETTINGS_FOLDERS) },
                            onAppFolders = { nav.navigate(Routes.SETTINGS_APP_FOLDERS) },
                            onEdit = { nav.navigate(Routes.SETTINGS_EDIT) },
                            onExport = { nav.navigate(Routes.SETTINGS_EXPORT) },
                            onBackup = { nav.navigate(Routes.SETTINGS_BACKUP) },
                            onAbout = { nav.navigate(Routes.SETTINGS_ABOUT) }
                        ),
                        onBack = { nav.popBackStack() }
                    )
                }
                destination(Routes.SETTINGS_APPEARANCE) { AppearanceSettingsScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_EDIT) { EditSettingsScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_EXPORT) { ExportDefaultsScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_BACKUP) { BackupSettingsScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_FOLDERS) { FoldersSettingsScreen(onBack = { nav.popBackStack() }) }
                destination(Routes.SETTINGS_APP_FOLDERS) { AppFoldersSettingsScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}

/** A destination whose content can use the shared transition and animated scopes of the nav host. */
private fun NavGraphBuilder.destination(route: String, arguments: List<NamedNavArgument> = emptyList(), content: @Composable () -> Unit) {
    composable(route, arguments = arguments) {
        CompositionLocalProvider(LocalNavAnimatedScope provides this) { content() }
    }
}

private fun share(context: android.content.Context, items: List<MediaItem>) {
    if (items.isEmpty()) return
    val intent = if (items.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, items[0].uri).setType(items[0].mimeType)
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
            .setType("*/*")
    }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null))
}

/** "Use as": hands the photo to whatever app can use it (wallpaper pickers, contact photos...). */
private fun useAs(context: android.content.Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_ATTACH_DATA)
        .setDataAndType(item.uri, item.mimeType)
        .putExtra("mimeType", item.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.wallpaper_use_as)))
}
