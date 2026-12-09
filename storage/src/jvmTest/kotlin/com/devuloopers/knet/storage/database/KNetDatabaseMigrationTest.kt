package com.devuloopers.knet.storage.database

import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class KNetDatabaseMigrationTest {
    @Test fun `version 39 preserves saved and draft sidebar order when adding stable positions`() = runBlocking {
        val root = Files.createTempDirectory("knet-v39-request-order-").toFile()
        val file = root.resolve("traffic.db")
        try {
            createDatabaseFromExportedSchema(file, 39)
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                for ((id, collection) in listOf("saved-z" to "saved", "saved-a" to "saved", "draft-z" to "c-unsaved", "draft-a" to "c-unsaved")) {
                    connection.execSQL(
                        """
                        INSERT INTO saved_requests (
                            id, folderId, collectionId, name, method, url, headersJson, bodyType, bodyContent,
                            authType, authToken, expectedStatus, authUsername, authPassword, apiKeyName, apiKeyValue,
                            apiKeyLocation, oauthHeaderPrefix, awsAccessKey, awsSecretKey, awsRegion, awsService,
                            preRequestScript, testScript, scriptLanguage
                        ) VALUES (
                            '$id', 'folder', '$collection', '$id', 'GET', 'https://example.test', '[]', 'NONE', '',
                            'NONE', '', 200, '', '', '', '', '', '', '', '', '', '', '', '', 'JAVASCRIPT'
                        )
                        """.trimIndent(),
                    )
                }
                connection.execSQL(
                    """
                    INSERT INTO api_studio_workspace_documents VALUES
                        ('w-a','websocket','websocket','a','GENERATED','WS',1,X'01',NULL,NULL,1,5),
                        ('w-z','websocket','websocket','z','GENERATED','WS',1,X'02',NULL,NULL,2,5),
                        ('g-a','grpc','grpc','grpc','GENERATED','gRPC',1,X'03','saved','folder',2,6)
                    """.trimIndent(),
                )
            }
            val database = DatabaseFactory.create(file)
            try {
                val requests = database.collectionDao().getAllRequestsFlow().first()
                val protocols = database.protocolDocumentDao().observeWorkspaceDocuments().first()
                assertEquals(listOf("saved-z", "saved-a"), requests.filter { it.collectionId == "saved" }.map { it.id })
                assertEquals(listOf("draft-a", "draft-z"), requests.filter { it.collectionId == "c-unsaved" }.map { it.id })
                assertEquals(listOf("g-a", "w-z", "w-a"), protocols.map { it.id })
                val orders = requests.map { it.addedOrder } + protocols.map { it.addedOrder }
                assertEquals((7L downTo 1L).toList(), orders)
                val legacy = requests.first { it.id == "saved-z" }
                database.collectionDao().insertRequest(legacy.copy(name = "Edited", addedOrder = 0))
                assertEquals(legacy.addedOrder, database.collectionDao().getRequestById(legacy.id)?.addedOrder)
            } finally {
                database.close()
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun `version 38 separates libraries without changing any existing device behavior`() = runBlocking {
        for (deviceCount in listOf(0, 2)) {
            val root = Files.createTempDirectory("knet-v38-library-").toFile()
            val file = root.resolve("traffic.db")
            try {
                createDatabaseFromExportedSchema(file, 38)
                BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                    repeat(deviceCount) { index -> connection.execSQL("INSERT INTO registered_devices VALUES ('device-$index','Same name','PAIRED_COMPANION',1,2,NULL)") }
                    connection.execSQL("INSERT INTO network_condition_settings VALUES (1,1,NULL,NULL)")
                    connection.execSQL("INSERT INTO protected_traffic_settings (singletonId,defaultAction,smartCompatibilityEnabled,automaticTlsFallbackEnabled) VALUES (1,'BLOCK',0,0)")
                    for (enabled in 0..1) {
                        connection.execSQL("INSERT INTO breakpoint_rules VALUES ('bp-$enabled','*/$enabled',443,'POST','BOTH',$enabled,7,'http',NULL)")
                        connection.execSQL("INSERT INTO network_condition_rules (id,normalizedHost,wildcard,port,profileId,enabled,priority) VALUES ('nc-$enabled','example.test',0,443,'legacy-profile',$enabled,9)")
                        connection.execSQL("INSERT INTO protected_traffic_rules (id,enabled,action,port,origin) VALUES ('pt-$enabled',$enabled,'TUNNEL',443,'USER')")
                    }
                }
                var database = DatabaseFactory.create(file)
                try {
                    val dao = database.devicePolicyDao()
                    assertEquals(deviceCount + 1, dao.workspaces().size)
                    assertEquals(deviceCount + 1, dao.breakpointActivations().count { it.enabled })
                    assertEquals(deviceCount + 1, dao.conditionActivations().count { it.enabled })
                    assertEquals(deviceCount + 1, dao.protectionActivations().count { it.enabled })
                    kotlin.test.assertTrue(dao.workspaces().all { it.networkEnabled && it.protectedAction == "BLOCK" && !it.automaticTlsFallback })
                    kotlin.test.assertTrue(database.breakpointRuleDao().getAllRules().all { it.libraryOwnerKey == null && it.libraryRevision == 1L && it.priority == 7 })
                    kotlin.test.assertTrue(database.networkConditionDao().getRules().all { it.libraryOwnerKey == null && it.priority == 9 })
                    database.registeredDeviceDao().upsertRegisteredDevice(com.devuloopers.knet.storage.device.entity.RegisteredDeviceEntity("future", "Same name", "PAIRED_COMPANION", 3, 3, null))
                    kotlin.test.assertTrue(dao.breakpointActivations().none { it.workspaceKey == "device:future" })
                } finally { database.close() }
                database = DatabaseFactory.create(file)
                try { assertEquals((deviceCount + 1) * 2, database.devicePolicyDao().conditionActivations().size) }
                finally { database.close() }
            } finally { root.deleteRecursively() }
        }
    }

    @Test fun `version 35 enables new fallback while preserving legacy preferences explicit action and rules`() {
        val root = Files.createTempDirectory("knet-v35-auto-fallback-").toFile()
        val file = root.resolve("traffic.db")
        try {
            createDatabaseFromExportedSchema(file, 35)
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.execSQL("INSERT INTO protected_traffic_settings (singletonId,defaultAction,smartCompatibilityEnabled) VALUES (1,'BLOCK',0)")
                connection.execSQL("INSERT INTO protected_traffic_rules (id,enabled,action,port,origin) VALUES ('manual',1,'INSPECT',443,'USER')")
            }
            val database = DatabaseFactory.create(file)
            try {
                runBlocking {
                    val settings = database.protectedTrafficDao().getSettings()!!
                    assertEquals("BLOCK", settings.defaultAction)
                    assertEquals(false, settings.smartCompatibilityEnabled)
                    assertEquals(true, settings.automaticTlsFallbackEnabled)
                    assertEquals("INSPECT", database.protectedTrafficDao().getRules().single().action)
                }
            } finally { database.close() }
        } finally { root.deleteRecursively() }
    }

    @Test
    fun `every retained schema generation migrates without deleting canonical sessions`() {
        listOf(13, 18, 22, 24, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39).forEach { version ->
            val root = Files.createTempDirectory("knet-v$version-migration-").toFile()
            val databaseFile = root.resolve("traffic.db")
            try {
                createDatabaseFromExportedSchema(databaseFile, version)
                BundledSQLiteDriver().open(databaseFile.absolutePath).use { connection ->
                    connection.execSQL(
                        "INSERT INTO capture_sessions " +
                            "(id, startedAtEpochMillis, endedAtEpochMillis, state, version) " +
                            "VALUES ('preserved-session-$version', 1, 2, 'CLOSED', 1)",
                    )
                    if (version == 18) {
                        connection.execSQL(
                            "INSERT INTO traffic_exchanges (" +
                                "id, sessionId, connectionId, connectionSequence, version, state, " +
                                "startedAtEpochMillis, completedAtEpochMillis, method, pathAndQuery, protocol, " +
                                "requestHeadersEncoded) VALUES (" +
                                "'legacy-exchange', 'preserved-session-18', 'legacy-connection', 1, 1, " +
                                "'COMPLETED', 3, 4, 'GET', '/', 'HTTP/1.1', 'H1:0:')",
                        )
                    }
                    if (version == 22) {
                        connection.execSQL(
                            "INSERT INTO duplex_messages (" +
                                "id, sessionId, connectionId, exchangeId, sequence, direction, messageKind, " +
                                "occurredAtEpochMillis, terminal) VALUES (" +
                                "'legacy-message', 'preserved-session-22', 'legacy-connection', " +
                                "'legacy-message-exchange', 7, 'SERVER_TO_CLIENT', 'BINARY', 8, 1)",
                        )
                    }
                    if (version >= 27) {
                        connection.execSQL(
                            "INSERT INTO network_condition_profiles (" +
                                "id, name, downloadBitsPerSecond, downloadUtilizationPercent, " +
                                "uploadBitsPerSecond, uploadUtilizationPercent, latencyMillis, jitterMillis, " +
                                "virtualMtuBytes, failureKind, failureProbabilityPercent, failureSeed, " +
                                "packetLossPercent, packetDuplicationPercent, packetReorderingPercent" +
                                ") VALUES (" +
                                "'migrated-profile', 'Migrated profile', 100000, 80, NULL, 100, 25, 5, " +
                                "1200, 'NONE', NULL, NULL, 4, 2, 3)",
                        )
                        connection.execSQL(
                            "INSERT INTO network_condition_rules (" +
                                "id, normalizedHost, wildcard, port, profileId, enabled" +
                                ") VALUES ('migrated-rule', 'video.example', 1, 443, 'migrated-profile', 1)",
                        )
                        connection.execSQL(
                            "INSERT INTO network_condition_settings (" +
                                "singletonId, enabled, globalProfileId, lastQuickAddProfileId" +
                                ") VALUES (1, 1, 'migrated-profile', 'migrated-profile')",
                        )
                    }
                }

                val database = DatabaseFactory.create(databaseFile)
                try {
                    val session = runBlocking {
                        database.canonicalCaptureDao().getSession("preserved-session-$version")
                    }
                    assertEquals("preserved-session-$version", session?.id)
                    if (version == 18) {
                        val exchange = runBlocking {
                            database.canonicalCaptureDao().getExchange("legacy-exchange")
                        }
                        assertEquals("legacy-exchange", exchange?.id)
                        assertEquals(1L, exchange?.captureSequence)
                    }
                    if (version == 22) {
                        val message = runBlocking {
                            database.canonicalCaptureDao().getDuplexMessagePage(
                                exchangeId = "legacy-message-exchange",
                                afterCaptureSequence = null,
                                limit = 10,
                            ).single()
                        }
                        assertEquals("legacy-message", message.id)
                        assertEquals(7L, message.captureSequence)
                        assertEquals("WEBSOCKET", message.protocol)
                        assertEquals("COMPLETE", message.state)
                    }
                    if (version >= 27) {
                        val settings = runBlocking { database.networkConditionDao().getSettings() }
                        val profile = runBlocking { database.networkConditionDao().getProfiles().single() }
                        val rule = runBlocking { database.networkConditionDao().getRules().single() }
                        assertEquals(true, settings?.enabled)
                        assertEquals("migrated-profile", settings?.globalProfileId)
                        assertEquals("migrated-profile", settings?.lastQuickAddProfileId)
                        assertEquals(100_000L, profile.downloadBitsPerSecond)
                        assertEquals(80, profile.downloadUtilizationPercent)
                        assertEquals(1_200, profile.virtualMtuBytes)
                        assertEquals(4, profile.packetLossPercent)
                        assertEquals("video.example", rule.normalizedHost)
                        assertEquals(true, rule.wildcard)
                        assertEquals(443, rule.port)
                        assertEquals("migrated-profile", rule.profileId)
                        assertEquals(0, rule.priority)
                        assertEquals("transport", rule.protocolId)
                        assertEquals("", rule.protocolCriteriaPayload)
                    }
                } finally {
                    database.close()
                }
            } finally {
                root.deleteRecursively()
            }
        }
    }

    @Test
    fun `smart compatibility upgrade enables new switch without replacing existing block policy`() {
        val root = Files.createTempDirectory("knet-smart-migration-").toFile()
        val file = root.resolve("traffic.db")
        try {
            createDatabaseFromExportedSchema(file, 32)
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.execSQL("INSERT INTO protected_traffic_settings (singletonId, defaultAction) VALUES (1, 'BLOCK')")
                connection.execSQL("INSERT INTO protected_service_groups (groupId, enabled) VALUES ('google-play-billing', 1)")
            }
            val firstDatabase = DatabaseFactory.create(file)
            try {
                val database = firstDatabase
                val settings = runBlocking { database.protectedTrafficDao().getSettings() }
                assertEquals("BLOCK", settings?.defaultAction)
                assertEquals(true, settings?.smartCompatibilityEnabled)
                runBlocking { database.protectedTrafficDao().upsertSettings(settings!!.copy(smartCompatibilityEnabled = false)) }
            } finally { firstDatabase.close() }
            val secondDatabase = DatabaseFactory.create(file)
            try {
                val database = secondDatabase
                val settings = runBlocking { database.protectedTrafficDao().getSettings() }
                assertEquals(false, settings?.smartCompatibilityEnabled)
                assertEquals("BLOCK", settings?.defaultAction)
            } finally { secondDatabase.close() }
        } finally { root.deleteRecursively() }
    }

    @Test
    fun `v34 completed opaque capture retains state counters and unknown closure evidence after upgrade`() {
        val root = Files.createTempDirectory("knet-close-migration-").toFile()
        val file = root.resolve("traffic.db")
        try {
            createDatabaseFromExportedSchema(file, 34)
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.execSQL("INSERT INTO opaque_flows (id, sessionId, connectionId, connectionSequence, version, state, " +
                    "startedAtEpochMillis, completedAtEpochMillis, destinationHost, transport, security, uploadedBytes, downloadedBytes) " +
                    "VALUES ('legacy-close', 'session', 'connection', 1, 7, 'COMPLETED', 100, 60100, 'store.example', 'TCP', 'TLS', 123, 456)")
            }
            val database = DatabaseFactory.create(file)
            try {
                val row = runBlocking { database.canonicalCaptureDao().getOpaqueFlow("legacy-close") }!!
                assertEquals("COMPLETED", row.state)
                assertEquals(7L, row.version)
                assertEquals(123L, row.uploadedBytes); assertEquals(456L, row.downloadedBytes)
                assertEquals(60100L, row.completedAtEpochMillis)
                assertEquals(null, row.closureInitiator); assertEquals(null, row.closureReason)
                assertEquals(null, row.closureObservedAtEpochMillis)
            } finally { database.close() }
        } finally { root.deleteRecursively() }
    }

    @Test fun `version 37 preserves queued cleanup and adds indexed reference and retry lookups`() {
        val root = Files.createTempDirectory("knet-v38-clear-indexes-").toFile()
        val file = root.resolve("traffic.db")
        try {
            createDatabaseFromExportedSchema(file, 37)
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.execSQL("INSERT INTO deletion_outbox (sessionId,bodyId,operation,createdAtEpochMillis,attemptCount,lastErrorCode) VALUES ('old-session','pending-body','DELETE_BODY',123,3,'body-delete-failed')")
            }
            val database = DatabaseFactory.create(file)
            try {
                val pending = runBlocking { database.canonicalCaptureDao().getDeletionWork(10).single() }
                assertEquals("pending-body", pending.bodyId)
                assertEquals(3, pending.attemptCount)
                assertEquals("body-delete-failed", pending.lastErrorCode)
                assertEquals(0L, pending.nextAttemptAtEpochMillis)
                BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                    val names = mutableSetOf<String>()
                    connection.prepare("SELECT name FROM sqlite_master WHERE type='index'").use { statement ->
                        while (statement.step()) names += statement.getText(0)
                    }
                    kotlin.test.assertTrue(names.containsAll(setOf("index_exchange_request_body", "index_exchange_response_body", "index_duplex_body", "index_deletion_due_id")))
                    val plan = mutableListOf<String>()
                    connection.prepare("EXPLAIN QUERY PLAN SELECT id FROM traffic_exchanges WHERE requestBodyId='body' OR responseBodyId='body'").use { statement ->
                        while (statement.step()) plan += statement.getText(3)
                    }
                    kotlin.test.assertTrue(plan.any { it.contains("index_exchange_request_body") })
                    kotlin.test.assertTrue(plan.any { it.contains("index_exchange_response_body") })
                    kotlin.test.assertFalse(plan.any { it.contains("SCAN traffic_exchanges") })
                }
            } finally { database.close() }
        } finally { root.deleteRecursively() }
    }

    private fun createDatabaseFromExportedSchema(databaseFile: File, version: Int) {
        val schemaFile = File(
            "schemas/com.devuloopers.knet.storage.database.KNetDatabase/$version.json",
        )
        val database = Json.parseToJsonElement(schemaFile.readText()).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(databaseFile.absolutePath).use { connection ->
            database.getValue("entities").jsonArray.forEach { entityElement ->
                val entity = entityElement.jsonObject
                val tableName = entity.getValue("tableName").jsonPrimitive.content
                connection.execSQL(
                    entity.getValue("createSql").jsonPrimitive.content.replace("${'$'}{TABLE_NAME}", tableName),
                )
                entity["indices"]?.jsonArray?.forEach { indexElement ->
                    connection.execSQL(
                        indexElement.jsonObject.getValue("createSql").jsonPrimitive.content
                            .replace("${'$'}{TABLE_NAME}", tableName),
                    )
                }
            }
            database["views"]?.jsonArray?.forEach { viewElement ->
                connection.execSQL(viewElement.jsonObject.getValue("createSql").jsonPrimitive.content)
            }
            database.getValue("setupQueries").jsonArray.forEach { query ->
                connection.execSQL(query.jsonPrimitive.content)
            }
            connection.execSQL("PRAGMA user_version = $version")
        }
    }
}
