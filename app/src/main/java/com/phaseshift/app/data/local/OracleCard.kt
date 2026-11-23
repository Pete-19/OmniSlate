package com.phaseshift.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "oracle_cards",
    indices = [
        Index(value = ["name"]),
        Index(value = ["typeLine"])
    ]
)
data class OracleCard(
    @PrimaryKey
    val oracleId: String,
    val name: String,
    val manaCost: String?,
    val cmc: Double,
    val typeLine: String,
    val oracleText: String?,
    val power: String?,
    val toughness: String?,
    val imageUriNormal: String?,
    val backImageUri: String?,
    val allPartsJson: String?
)

@Fts4(contentEntity = OracleCard::class)
@Entity(tableName = "oracle_cards_fts")
data class OracleCardFts(
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "typeLine")
    val typeLine: String,
    @ColumnInfo(name = "oracleText")
    val oracleText: String?
)
