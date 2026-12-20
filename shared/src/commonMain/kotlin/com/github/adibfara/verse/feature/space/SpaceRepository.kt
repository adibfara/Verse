package com.github.adibfara.verse.feature.space

import com.github.adibfara.verse.core.common.currentTimeMillis
import com.github.adibfara.verse.core.filesystem.SpaceFileSystem
import com.github.adibfara.verse.core.filesystem.SpaceFileSystemFactory
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.Space
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.platform.LocationResolver
import com.github.adibfara.verse.feature.favorites.FavoritesRepository
import com.github.adibfara.verse.feature.favorites.ReferenceTrackingFileSystem
import com.github.adibfara.verse.feature.icons.IconsRepository
import com.github.adibfara.verse.feature.locks.LockedRepository
import com.github.adibfara.verse.feature.references.ReferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class OpenedSpace(
    val space: Space,
    val fileSystem: SpaceFileSystem,
    val favorites: FavoritesRepository,
    val locked: LockedRepository,
    val icons: IconsRepository,
    val initialFile: FilePath? = null,
)

class SpaceRepository(
    private val fileSystemFactory: SpaceFileSystemFactory,
    private val locationResolver: LocationResolver,
    private val settingsStore: SettingsStore,
) {

    private val openedSpace = MutableStateFlow<OpenedSpace?>(null)

    val current: StateFlow<OpenedSpace?> = openedSpace.asStateFlow()

    fun spaceAt(location: String, ephemeral: Boolean = false): Space = Space(
        id = SpaceId(location),
        name = locationResolver.nameOf(location),
        location = location,
        isEphemeral = ephemeral,
    )

    fun createSpace(space: Space, initialFile: FilePath? = null): OpenedSpace {
        val raw = fileSystemFactory.create(space)
        val references = ReferencesStore(raw)
        val favorites = FavoritesRepository(raw, references)
        val locked = LockedRepository(raw, references)
        val icons = IconsRepository(raw, references)
        val fileSystem = ReferenceTrackingFileSystem(raw, favorites, locked, references, icons)
        return OpenedSpace(
            space = space,
            fileSystem = fileSystem,
            favorites = favorites,
            locked = locked,
            icons = icons,
            initialFile = initialFile,
        )
    }

    fun createFolderSpace(location: String): OpenedSpace = createSpace(spaceAt(location))

    fun createSingleFileSpace(filePath: String): OpenedSpace? {
        val parent = locationResolver.parentOf(filePath) ?: return null
        val space = spaceAt(parent, ephemeral = true)
        val relative = locationResolver.relativize(parent, filePath) ?: return null
        return createSpace(space, initialFile = FilePath(relative))
    }

    fun updateCurrent(transform: (OpenedSpace) -> OpenedSpace) {
        openedSpace.update { opened -> opened?.let(transform) }
    }

    fun activate(opened: OpenedSpace, remember: Boolean = true, updateDefault: Boolean = true): OpenedSpace {
        openedSpace.value = opened
        if (remember) {
            settingsStore.rememberSpace(
                space = opened.space,
                openedAt = currentTimeMillis(),
                updateDefault = updateDefault && !opened.space.isEphemeral,
            )
        }
        return opened
    }

    fun open(space: Space): OpenedSpace = activate(createSpace(space), remember = true)

    fun openFolder(location: String): OpenedSpace = activate(createFolderSpace(location), remember = true)

    fun openSingleFile(filePath: String): OpenedSpace? {
        val opened = createSingleFileSpace(filePath) ?: return null
        return activate(opened, remember = false)
    }

    fun close() {
        openedSpace.value = null
    }

    fun isDirectory(location: String): Boolean = locationResolver.isDirectory(location)

    fun isFile(location: String): Boolean = locationResolver.isFile(location)
}
