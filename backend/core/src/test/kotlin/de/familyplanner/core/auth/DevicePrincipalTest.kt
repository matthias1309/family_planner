package de.familyplanner.core.auth

import de.familyplanner.core.device.DeviceId
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevicePrincipalTest {
    private fun principal(role: Role) = DevicePrincipal(DeviceId("device"), MemberId("member"), role)

    @Test
    fun `a principal becomes an actor with the same member and role`() {
        assertEquals(Actor(MemberId("member"), Role.CHILD), principal(Role.CHILD).toActor())
    }

    @Test
    fun `only the parent role makes an actor a parent`() {
        assertTrue(principal(Role.PARENT).toActor().isParent)
        assertFalse(principal(Role.CHILD).toActor().isParent)
    }
}
