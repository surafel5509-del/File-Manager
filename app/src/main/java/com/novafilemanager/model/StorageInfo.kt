package com.novafilemanager.model

import android.os.Environment
import android.os.StatFs

/**
 * Holds storage statistics for a given path.
 */
data class StorageInfo(
    val totalBytes: Long = 0,
    val freeBytes: Long = 0,
    val usableBytes: Long = 0,
    val path: String = ""
) {
    val usedBytes: Long get() = totalBytes - freeBytes
    val usagePercent: Float get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes) * 100 else 0f
}

object StorageInfo {
    fun fromPath(path: String): StorageInfo {
        val stat = StatFs(path)
        val blockSize = stat.blockSizeLong.toLong()
        val totalBlocks = stat.blockCountLong.toLong()
        val availableBlocks = stat.availableBlocksLong.toLong()
        return StorageInfo(
            totalBytes = totalBlocks * blockSize,
            freeBytes = availableBlocks * blockSize,
            usableBytes = availableBlocks * blockSize,
            path = path
        )
    }
}
