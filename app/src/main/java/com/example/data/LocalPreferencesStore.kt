package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "sewa_iphone_easy_prefs")

data class SavedPrinter(
    val name: String,
    val address: String
)

data class PosDraft(
    val unitId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val collateralType: String = "KTP Asli",
    val durationPackage: String = DurationPackage.HOURS_24.name,
    val fulfillmentMethod: String = FulfillmentMethod.PICK_UP.name,
    val codAddress: String = "",
    val codFee: String = "",
    val notes: String = ""
)

class LocalPreferencesStore(private val context: Context) {

    private object Keys {
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")

        val DRAFT_UNIT_ID = stringPreferencesKey("draft_unit_id")
        val DRAFT_CUSTOMER_NAME = stringPreferencesKey("draft_customer_name")
        val DRAFT_CUSTOMER_PHONE = stringPreferencesKey("draft_customer_phone")
        val DRAFT_COLLATERAL = stringPreferencesKey("draft_collateral")
        val DRAFT_DURATION = stringPreferencesKey("draft_duration")
        val DRAFT_FULFILLMENT = stringPreferencesKey("draft_fulfillment")
        val DRAFT_COD_ADDRESS = stringPreferencesKey("draft_cod_address")
        val DRAFT_COD_FEE = stringPreferencesKey("draft_cod_fee")
        val DRAFT_NOTES = stringPreferencesKey("draft_notes")

        fun catalogSeededKey(uid: String) = booleanPreferencesKey("catalog_seeded_$uid")
    }

    val savedPrinterFlow: Flow<SavedPrinter?> = context.appDataStore.data.map { prefs ->
        val name = prefs[Keys.PRINTER_NAME]
        val address = prefs[Keys.PRINTER_ADDRESS]
        if (!name.isNullOrBlank() && !address.isNullOrBlank()) {
            SavedPrinter(name = name, address = address)
        } else null
    }

    val posDraftFlow: Flow<PosDraft> = context.appDataStore.data.map { prefs ->
        PosDraft(
            unitId = prefs[Keys.DRAFT_UNIT_ID] ?: "",
            customerName = prefs[Keys.DRAFT_CUSTOMER_NAME] ?: "",
            customerPhone = prefs[Keys.DRAFT_CUSTOMER_PHONE] ?: "",
            collateralType = prefs[Keys.DRAFT_COLLATERAL] ?: "KTP Asli",
            durationPackage = prefs[Keys.DRAFT_DURATION] ?: DurationPackage.HOURS_24.name,
            fulfillmentMethod = prefs[Keys.DRAFT_FULFILLMENT] ?: FulfillmentMethod.PICK_UP.name,
            codAddress = prefs[Keys.DRAFT_COD_ADDRESS] ?: "",
            codFee = prefs[Keys.DRAFT_COD_FEE] ?: "",
            notes = prefs[Keys.DRAFT_NOTES] ?: ""
        )
    }

    fun isCatalogSeededFlow(uid: String): Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[Keys.catalogSeededKey(uid)] == true
    }

    suspend fun markCatalogSeeded(uid: String) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.catalogSeededKey(uid)] = true
        }
    }

    suspend fun savePrinter(name: String, address: String) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.PRINTER_NAME] = name
            prefs[Keys.PRINTER_ADDRESS] = address
        }
    }

    suspend fun savePosDraft(draft: PosDraft) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.DRAFT_UNIT_ID] = draft.unitId
            prefs[Keys.DRAFT_CUSTOMER_NAME] = draft.customerName
            prefs[Keys.DRAFT_CUSTOMER_PHONE] = draft.customerPhone
            prefs[Keys.DRAFT_COLLATERAL] = draft.collateralType
            prefs[Keys.DRAFT_DURATION] = draft.durationPackage
            prefs[Keys.DRAFT_FULFILLMENT] = draft.fulfillmentMethod
            prefs[Keys.DRAFT_COD_ADDRESS] = draft.codAddress
            prefs[Keys.DRAFT_COD_FEE] = draft.codFee
            prefs[Keys.DRAFT_NOTES] = draft.notes
        }
    }

    suspend fun clearPosDraft() {
        context.appDataStore.edit { prefs ->
            prefs.remove(Keys.DRAFT_UNIT_ID)
            prefs.remove(Keys.DRAFT_CUSTOMER_NAME)
            prefs.remove(Keys.DRAFT_CUSTOMER_PHONE)
            prefs.remove(Keys.DRAFT_COLLATERAL)
            prefs.remove(Keys.DRAFT_DURATION)
            prefs.remove(Keys.DRAFT_FULFILLMENT)
            prefs.remove(Keys.DRAFT_COD_ADDRESS)
            prefs.remove(Keys.DRAFT_COD_FEE)
            prefs.remove(Keys.DRAFT_NOTES)
        }
    }
}
