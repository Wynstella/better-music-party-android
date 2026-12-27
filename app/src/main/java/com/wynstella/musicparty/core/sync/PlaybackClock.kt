package com.wynstella.musicparty.core.sync

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign

enum class SyncReason { TRACK, SEEK, STATE, HEARTBEAT }

enum class SyncAction { NONE, FORCE, CORRECT }

/**
 * 房间服务端时钟同步器：
 * - 区分新切歌(TRACK)、房主拖动(SEEK)、状态同步(STATE)与心跳校准(HEARTBEAT)
 * - 放宽心跳与状态微漂移容差，配合连续同向采样防抖，彻底杜绝网络抖动导致的“隔十几秒卡一下”
 */
class PlaybackClock {

    private var anchorPositionSec: Double = 0.0
    private var anchorWallMs: Long = 0L
    private var roomPaused: Boolean = false
    private var prepareUntilMs: Long = 0L

    private var driftCount: Int = 0
    private var driftDirection: Double = 0.0
    private var driftWindowStartMs: Long = 0L
    private var lastHeartbeatSampleMs: Long = 0L

    fun reset(nowMs: Long = System.currentTimeMillis()) {
        anchorPositionSec = 0.0
        anchorWallMs = nowMs
        roomPaused = false
        prepareUntilMs = 0L
        clearDrift()
    }

    fun isRoomPaused(): Boolean = roomPaused

    fun remainingPrepareMs(nowMs: Long = System.currentTimeMillis()): Long =
        max(0L, prepareUntilMs - nowMs)

    fun currentRoomPositionSec(nowMs: Long = System.currentTimeMillis()): Double {
        if (prepareUntilMs > nowMs) return 0.0
        if (roomPaused || anchorWallMs == 0L) return max(0.0, anchorPositionSec)
        val elapsedSec = (nowMs - anchorWallMs) / 1000.0
        return max(0.0, anchorPositionSec + elapsedSec)
    }

    fun update(
        serverPositionSec: Double,
        isRoomPaused: Boolean,
        localPositionSec: Double,
        isLocalPaused: Boolean,
        reason: SyncReason,
        nowMs: Long = System.currentTimeMillis()
    ): SyncAction {
        roomPaused = isRoomPaused

        if (serverPositionSec < 0.0) {
            anchorPositionSec = 0.0
            anchorWallMs = nowMs - (serverPositionSec * 1000.0).toLong()
            prepareUntilMs = anchorWallMs
            clearDrift()
            return SyncAction.FORCE
        }

        prepareUntilMs = 0L
        anchorPositionSec = serverPositionSec
        anchorWallMs = nowMs

        return when (reason) {
            SyncReason.TRACK, SyncReason.SEEK -> {
                clearDrift()
                SyncAction.FORCE
            }

            SyncReason.STATE -> {
                clearDrift()
                val drift = abs(localPositionSec - serverPositionSec)
                // 同曲状态同步时，仅在漂移超过 1.8 秒才做 seek，防止切前后台或重连时出现“必卡一下”
                if (!isRoomPaused && !isLocalPaused && drift > 1.8) {
                    SyncAction.FORCE
                } else {
                    SyncAction.NONE
                }
            }

            SyncReason.HEARTBEAT -> {
                if (isRoomPaused || isLocalPaused) {
                    clearDrift()
                    return SyncAction.NONE
                }
                val diff = serverPositionSec - localPositionSec
                val drift = abs(diff)
                if (drift < 2.6) {
                    clearDrift()
                    return SyncAction.NONE
                }
                if (nowMs - lastHeartbeatSampleMs < 900L) {
                    return SyncAction.NONE
                }
                lastHeartbeatSampleMs = nowMs

                val dir = sign(diff)
                if (driftCount == 0 || dir != driftDirection || nowMs - driftWindowStartMs > 40_000L) {
                    driftCount = 1
                    driftDirection = dir
                    driftWindowStartMs = nowMs
                } else {
                    driftCount++
                }

                val requiredSamples = if (drift <= 6.0) 3 else 2
                if (driftCount >= requiredSamples) {
                    clearDrift()
                    SyncAction.CORRECT
                } else {
                    SyncAction.NONE
                }
            }
        }
    }

    private fun clearDrift() {
        driftCount = 0
        driftDirection = 0.0
        driftWindowStartMs = 0L
    }
}
