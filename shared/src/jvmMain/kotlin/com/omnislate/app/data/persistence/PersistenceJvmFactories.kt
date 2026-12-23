package com.omnislate.app.data.persistence

import com.omnislate.app.platform.PlatformFileStorage
import kotlinx.serialization.json.Json
import java.io.File

fun FriendsRepository(rootDir: File): FriendsRepository =
    FriendsRepository(PlatformFileStorage(rootDir.absolutePath))

fun MatchPersistenceRepository(
    rootFilesDir: File,
    json: Json = MatchPersistenceRepository.defaultJson
): MatchPersistenceRepository = MatchPersistenceRepository(
    storage = PlatformFileStorage(rootFilesDir.absolutePath),
    json = json
)
