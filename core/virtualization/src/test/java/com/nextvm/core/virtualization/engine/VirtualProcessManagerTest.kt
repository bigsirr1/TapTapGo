package com.nextvm.core.virtualization.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class VirtualProcessManagerTest {

    @Test
    fun allocationIsStableUntilExplicitRelease() {
        val manager = VirtualProcessManager(maxSlots = 2)

        val firstSlot = manager.allocateSlot("first")

        assertEquals(0, firstSlot)
        assertEquals(firstSlot, manager.allocateSlot("first"))
        assertEquals(1, manager.allocateSlot("second"))
        assertEquals(-1, manager.allocateSlot("third"))

        manager.releaseSlot(firstSlot)

        assertEquals(0, manager.allocateSlot("third"))
    }

    @Test
    fun concurrentAllocationsNeverShareASlot() {
        val manager = VirtualProcessManager(maxSlots = 10)
        val threads = (0 until 20).map { index ->
            Thread { manager.allocateSlot("instance-$index") }
        }

        threads.forEach(Thread::start)
        threads.forEach(Thread::join)

        val assignedSlots = manager.getAllSlots()
            .filter { it.isOccupied }
            .map { it.slotIndex }

        assertEquals(10, assignedSlots.distinct().size)
        assertEquals(10, assignedSlots.size)
    }
}
