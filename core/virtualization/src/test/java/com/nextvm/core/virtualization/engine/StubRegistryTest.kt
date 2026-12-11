package com.nextvm.core.virtualization.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StubRegistryTest {

    @Test
    fun repeatedLaunchKeyReusesSameStub() {
        val registry = StubRegistry()

        val first = registry.resolveStub(0, "standard", "instance:MainActivity:standard")
        val second = registry.resolveStub(0, "standard", "instance:MainActivity:standard")

        assertEquals("com.nextvm.app.stub.P0\$Standard00", first)
        assertEquals(first, second)
    }

    @Test
    fun releasedStubCanBeAllocatedAgain() {
        val registry = StubRegistry()
        val first = registry.resolveStub(0, "singleTop", "first")!!

        registry.releaseStub(first)

        assertEquals(first, registry.resolveStub(0, "singleTop", "retry"))
    }

    @Test
    fun releasingSlotReclaimsAllActivityStubs() {
        val registry = StubRegistry()
        val first = registry.resolveStub(0, "singleTop", "first")!!
        registry.resolveStub(0, "singleTop", "second")

        assertNull(registry.resolveStub(0, "singleTop", "third"))

        registry.releaseAllStubsForSlot(0)

        assertEquals(first, registry.resolveStub(0, "singleTop", "retry"))
    }

    @Test
    fun invalidSlotHasNoStubMapping() {
        val registry = StubRegistry()

        assertNull(registry.resolveStub(-1, "standard"))
        assertNull(registry.resolveStub(10, "standard"))
    }
}
