package de.familyplanner.calendar.web

import de.familyplanner.api.model.CalendarEntryListResponse
import de.familyplanner.api.model.CalendarEntryResponse
import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryId
import de.familyplanner.calendar.entry.CalendarService
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.requireParent
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.auth.uuidParameter
import de.familyplanner.core.error.AppException
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import de.familyplanner.api.model.CalendarEntryInput as ApiCalendarEntryInput

fun Route.calendarRoutes(calendar: CalendarService) {
    authenticate(AUTH_DEVICE) {
        readRoutes(calendar)
        writeRoutes(calendar)
    }
}

private fun Route.readRoutes(calendar: CalendarService) {
    get("/api/v1/calendar/entries") {
        val entries = calendar.list(call.requiredQuery("from"), call.requiredQuery("to"))
        call.respond(CalendarEntryListResponse(success = true, data = entries.map { it.toApi() }))
    }
    get("/api/v1/calendar/entries/{entryId}") {
        call.respondEntry(calendar.get(call.entryId()))
    }
}

/** Writing routes check the role before reading the body (403 before 400). */
private fun Route.writeRoutes(calendar: CalendarService) {
    post("/api/v1/calendar/entries") {
        call.requireParent()
        val actor = call.principalOrThrow().toActor()
        val entry = calendar.create(actor, call.receive<ApiCalendarEntryInput>().toInput())
        call.respondEntry(entry, HttpStatusCode.Created)
    }
    put("/api/v1/calendar/entries/{entryId}") {
        call.requireParent()
        val actor = call.principalOrThrow().toActor()
        val id = call.entryId()
        call.respondEntry(calendar.update(actor, id, call.receive<ApiCalendarEntryInput>().toInput()))
    }
    delete("/api/v1/calendar/entries/{entryId}") {
        call.requireParent()
        calendar.delete(call.principalOrThrow().toActor(), call.entryId())
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun ApplicationCall.requiredQuery(name: String): String =
    request.queryParameters[name] ?: throw AppException.Validation("Parameter '$name' fehlt")

private fun ApplicationCall.entryId() = CalendarEntryId(uuidParameter("entryId"))

private suspend fun ApplicationCall.respondEntry(
    entry: CalendarEntry,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(status, CalendarEntryResponse(success = true, data = entry.toApi()))
