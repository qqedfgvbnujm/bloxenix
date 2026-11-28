package com.bloxenix.player.data.migration

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.util.Constants

object DatabaseMigrationManager {

    private val handler = Handler(Looper.getMainLooper())

    private val collectionsToMigrate = listOf(
        Constants.COLLECTION_USERS,
        Constants.COLLECTION_WORLDS,
        Constants.COLLECTION_GROUPS,
        Constants.COLLECTION_PROMOS,
        Constants.COLLECTION_GIVEAWAYS,
        Constants.COLLECTION_SHOP_ITEMS,
        Constants.COLLECTION_INVENTORY_ITEMS,
        Constants.COLLECTION_GAME_PASSES,
        "plugins"
    )

    fun migrateFirebaseToSupabase(
        context: Context,
        onProgress: (currentCollection: String, progressPct: Int) -> Unit,
        onSuccess: (migratedCount: Int) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SupabaseClient.isConfigured(context)) {
            onError("Supabase credentials are not fully configured in Admin Settings.")
            return
        }

        var totalMigrated = 0
        var collectionIndex = 0

        fun processNextCollection() {
            if (collectionIndex >= collectionsToMigrate.size) {
                handler.post { onSuccess(totalMigrated) }
                return
            }

            val collection = collectionsToMigrate[collectionIndex]
            val pct = ((collectionIndex.toFloat() / collectionsToMigrate.size) * 100).toInt()
            handler.post { onProgress(collection, pct) }

            SupabaseClient.createCollection(context, collection, onSuccess = {
                FirebaseClient.getRecordsList(
                    collection = collection,
                    perPage = 100,
                    onSuccess = { items ->
                        if (items.isEmpty()) {
                            collectionIndex++
                            processNextCollection()
                            return@getRecordsList
                        }

                        var itemIndex = 0
                        fun migrateNextItem() {
                            if (itemIndex >= items.size) {
                                collectionIndex++
                                processNextCollection()
                                return
                            }

                            val item = items[itemIndex]
                            val docId = item.get("id")?.asString ?: "doc_$itemIndex"
                            val dataMap = FirebaseClient.gson.fromJson(item, Map::class.java) as Map<String, Any?>

                            SupabaseClient.createRecord(
                                context = context,
                                collectionId = collection,
                                documentId = docId,
                                dataMap = dataMap,
                                onSuccess = {
                                    totalMigrated++
                                    itemIndex++
                                    migrateNextItem()
                                },
                                onError = {
                                    totalMigrated++
                                    itemIndex++
                                    migrateNextItem()
                                }
                            )
                        }

                        migrateNextItem()
                    },
                    onError = {
                        collectionIndex++
                        processNextCollection()
                    }
                )
            }, onError = {
                collectionIndex++
                processNextCollection()
            })
        }

        processNextCollection()
    }
}
