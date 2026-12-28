package de.familyplanner.app

import de.familyplanner.core.events.DomainEventDispatcher
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.events.recordEvent
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.io.TempDir
import org.koin.ktor.ext.get
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test

class ApplicationShutdownTest {
    @TempDir
    lateinit var dir: Path

    /** The catch-up then continues after Koin has closed its scope; a lookup at that point fails (ADR-0016). */
    @Test
    fun `REQ-OPS-001 stopping during the startup catch-up raises no error`() =
        testApplication {
            val delivering = CompletableDeferred<Unit>()
            application {
                module(testConfig(dir))
                transaction(get<Database>()) {
                    recordEvent(ScheduledEntryWithdrawn("test", "1", withdrawnAt = 0), Instant.EPOCH)
                }
                get<DomainEventDispatcher>().subscribe("shutdown-test") {
                    delivering.complete(Unit)
                    awaitCancellation()
                }
            }

            startApplication()
            delivering.await()
        }
}
