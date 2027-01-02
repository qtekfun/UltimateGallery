package com.alforjadigital.ultimategallery.data.folders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFolderIdsTest {
    @Test
    fun internalStorageAndCards() {
        assertEquals("primary:Pictures/Trips", DeviceFolderIds.of("/storage/emulated/0/Pictures/Trips"))
        assertEquals("primary:DCIM/Camera", DeviceFolderIds.of("/storage/emulated/10/DCIM/Camera/"))
        assertEquals("1234-ABCD:DCIM/Camera", DeviceFolderIds.of("/storage/1234-ABCD/DCIM/Camera"))
    }

    @Test
    fun anythingElseIsOutOfReach() {
        assertNull(DeviceFolderIds.of("/storage/emulated/0"))
        assertNull(DeviceFolderIds.of("/storage/self/primary/DCIM"))
        assertNull(DeviceFolderIds.of("/data/media/0/DCIM"))
    }

    @Test
    fun aGrantReachesItsFolderAndTheOnesInside() {
        assertTrue(DeviceFolderIds.covers("primary:Pictures/Trips", "primary:Pictures/Trips"))
        assertTrue(DeviceFolderIds.covers("primary:pictures", "primary:Pictures/Trips"))
        assertFalse(DeviceFolderIds.covers("primary:Pictures/Trip", "primary:Pictures/Trips"))
        assertFalse(DeviceFolderIds.covers("primary:Pictures/Trips", "primary:Pictures"))
        assertFalse(DeviceFolderIds.covers("1234-ABCD:Pictures", "primary:Pictures/Trips"))
    }
}
