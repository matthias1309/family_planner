package de.familyplanner.meals.fakes

private val SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

/** Bytes that pass the JPEG signature check; [marker] makes two images distinguishable. */
fun jpeg(
    size: Int = 64,
    marker: Byte = 0,
): ByteArray = ByteArray(size) { SIGNATURE.getOrElse(it) { marker } }
